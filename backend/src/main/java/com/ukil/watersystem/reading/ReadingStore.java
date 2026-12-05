package com.ukil.watersystem.reading;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 회차·검침 기록을 읽고 쓰는 SQL 모음. 입주민·경비원·관리자 기능이 함께 쓴다.
 * 업무 규칙(언제 적을 수 있는지, 확인 필요인지)은 여기 두지 않고 각 서비스가 정한다.
 */
@Component
public class ReadingStore {

	/** 검침 기록 한 건 */
	public record Reading(long id, BigDecimal value, String source, Instant submittedAt, Instant updatedAt,
			boolean editedByAdmin, String reviewStatus, String reviewReason) {

		public WrittenBy writtenBy() {
			return WrittenBy.of(source, editedByAdmin);
		}
	}

	/** 직전 회차의 값 (D-013: 같은 세대의 가장 최근 이전 회차 기록) */
	public record Previous(LocalDate yearMonth, BigDecimal value) {
	}

	private final JdbcClient jdbc;

	ReadingStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public MeterSettings settings() {
		return MeterSettings.load(jdbc);
	}

	public Optional<Period> period(LocalDate yearMonth) {
		return jdbc.sql("""
				SELECT id, year_month, opens_at, deadline_at, penalty_applied_at
				  FROM reading_period WHERE year_month = :ym
				""").param("ym", yearMonth).query(ReadingStore::period).optional();
	}

	public Optional<Period> periodById(long id) {
		return jdbc.sql("""
				SELECT id, year_month, opens_at, deadline_at, penalty_applied_at
				  FROM reading_period WHERE id = :id
				""").param("id", id).query(ReadingStore::period).optional();
	}

	/**
	 * 한 세대의 한 회차 기록.
	 *
	 * @param lock true 면 이 줄을 잠근다(FOR UPDATE). 고치기 전에 읽을 때 쓴다
	 */
	public Optional<Reading> reading(long unitId, long periodId, boolean lock) {
		return jdbc.sql("""
				SELECT r.id, r.value, r.source, r.submitted_at, r.updated_at, coalesce(ua.role = 'ADMIN' AND r.updated_by IS DISTINCT FROM r.created_by, false) AS edited_by_admin,
				       r.review_status, r.review_reason
				  FROM meter_reading r
				  LEFT JOIN account ua ON ua.id = r.updated_by
				 WHERE r.unit_id = :unitId AND r.period_id = :periodId
				""" + (lock ? " FOR UPDATE OF r" : ""))
			.param("unitId", unitId)
			.param("periodId", periodId)
			.query((rs, i) -> new Reading(rs.getLong(1), rs.getBigDecimal(2), rs.getString(3), instant(rs, 4),
					instant(rs, 5), rs.getBoolean(6), rs.getString(7), rs.getString(8)))
			.optional();
	}

	/** 이 회차보다 앞선 가장 최근 기록. 중간 회차가 비어 있으면 그 앞의 기록이다 */
	public Optional<Previous> previous(long unitId, LocalDate yearMonth) {
		return jdbc.sql("""
				SELECT p.year_month, r.value
				  FROM meter_reading r JOIN reading_period p ON p.id = r.period_id
				 WHERE r.unit_id = :unitId AND p.year_month < :ym
				 ORDER BY p.year_month DESC LIMIT 1
				""")
			.param("unitId", unitId)
			.param("ym", yearMonth)
			.query((rs, i) -> new Previous(rs.getObject(1, LocalDate.class), rs.getBigDecimal(2)))
			.optional();
	}

	/**
	 * 세대 줄을 잠근다. 같은 집에 동시에 두 번 보내도(두 번 누름, 두 기기) 하나씩 차례로 처리되어 기록이 한 줄만 생긴다.
	 * 트랜잭션이 끝나면 풀린다.
	 */
	public void lockUnit(long unitId) {
		jdbc.sql("SELECT id FROM unit WHERE id = :id FOR UPDATE").param("id", unitId).query(Long.class).single();
	}

	public void insert(long unitId, long periodId, BigDecimal value, String source, long accountId,
			Review review) {
		jdbc.sql("""
				INSERT INTO meter_reading (unit_id, period_id, value, source, created_by, updated_by,
				                           review_status, review_reason)
				VALUES (:unitId, :periodId, :value, :source, :accountId, :accountId, :status, :reason)
				""")
			.param("unitId", unitId)
			.param("periodId", periodId)
			.param("value", value)
			.param("source", source)
			.param("accountId", accountId)
			.param("status", review.status())
			.param("reason", review.reason())
			.update();
	}

	/** 값을 고친다. 처음 적은 사람(created_by)과 적은 시각(submitted_at)은 그대로 두고, 고친 사람과 시각만 바꾼다 */
	public void update(long readingId, BigDecimal value, String source, long accountId, Review review) {
		jdbc.sql("""
				UPDATE meter_reading
				   SET value = :value, source = :source, updated_by = :accountId, updated_at = now(),
				       review_status = :status, review_reason = :reason, reviewed_by = NULL, reviewed_at = NULL
				 WHERE id = :id
				""")
			.param("id", readingId)
			.param("value", value)
			.param("source", source)
			.param("accountId", accountId)
			.param("status", review.status())
			.param("reason", review.reason())
			.update();
	}

	/** "확인 필요"를 확인 완료로 바꾼다. 사유(작아짐 등)는 남겨 둔다 */
	public void resolveReview(long readingId, long accountId) {
		jdbc.sql("""
				UPDATE meter_reading
				   SET review_status = 'RESOLVED', reviewed_by = :accountId, reviewed_at = now()
				 WHERE id = :id AND review_status = 'NEEDS_REVIEW'
				""").param("id", readingId).param("accountId", accountId).update();
	}

	/** 확인 필요 여부 (D-012). status 는 NONE / NEEDS_REVIEW, reason 은 NONE 이면 비어 있다 */
	public record Review(String status, String reason) {

		public static final Review NONE = new Review("NONE", null);

		/** 직전 값보다 작으면 막지 않고 "확인 필요(작아짐)"로 표시한다. 비교할 값이 없으면 넘어간다 (D-013) */
		public static Review compare(BigDecimal value, Optional<Previous> previous) {
			return previous.filter(p -> value.compareTo(p.value()) < 0)
				.map(p -> new Review("NEEDS_REVIEW", "DECREASED"))
				.orElse(NONE);
		}
	}

	static Period period(ResultSet rs, int rowNum) throws SQLException {
		return new Period(rs.getLong("id"), rs.getObject("year_month", LocalDate.class), instant(rs, "opens_at"),
				instant(rs, "deadline_at"), instant(rs, "penalty_applied_at"));
	}

	static Instant instant(ResultSet rs, int column) throws SQLException {
		OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

	static Instant instant(ResultSet rs, String column) throws SQLException {
		OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}
}

package com.ukil.watersystem.admin;

import com.ukil.watersystem.account.Role;
import com.ukil.watersystem.audit.AuditLog;
import com.ukil.watersystem.audit.AuditLog.Action;
import com.ukil.watersystem.audit.AuditLog.ReadingSnapshot;
import com.ukil.watersystem.reading.MeterSettings;
import com.ukil.watersystem.reading.Period;
import com.ukil.watersystem.reading.ReadingStore;
import com.ukil.watersystem.reading.ReadingStore.Reading;
import com.ukil.watersystem.reading.ReadingStore.Review;
import com.ukil.watersystem.reading.WrittenBy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 세대 상세 (P7). 한 집의 달마다 기록과 변경 이력을 보고, 대신 적거나 고치거나 확인 완료로 표시한다.
 *
 * 규칙 (D-035)
 * - 기록이 없는 달에 적으면 "대신 적기"(ADMIN_PROXY, 이력 PROXY_ENTRY). 사유는 적지 않아도 된다.
 * - 기록이 있는 달을 바꾸면 "고치기"(이력 READING_UPDATE). 사유를 꼭 적는다. 처음 적은 사람과 출처는 그대로 두고
 *   고친 사람만 관리자로 바뀐다. 그래서 입주민 화면에 "관리사무소가 고침"으로 보인다 (D-010).
 * - 관리자가 적거나 고친 값은 관리자가 확인한 값이므로 "확인 필요"를 붙이지 않는다.
 * - 값 저장과 변경 이력은 한 트랜잭션이다. 같은 집에 동시에 보내도 세대 줄을 잠가 차례로 처리한다.
 */
@Service
class UnitDetailService {

	enum ErrorCode {
		/** 계량기 자릿수 밖 */
		INVALID_VALUE,
		/** 고칠 때 사유가 비어 있음 */
		REASON_REQUIRED,
		/** 확인 완료로 바꿀 "확인 필요"가 없음 */
		NOTHING_TO_REVIEW
	}

	record Unit(long id, String building, String unitNo, String residentLoginId) {
	}

	/** 한 달. 기록이 없으면 value 등이 비어 있다 */
	record Month(Period period, Period.Phase phase, BigDecimal value, BigDecimal usage, WrittenBy writtenBy,
			Instant submittedAt, Instant updatedAt, String reviewStatus, String reviewReason) {
	}

	/** 변경 이력 한 줄. 값은 {"period", "value", "source"} JSON 에서 꺼낸 것 */
	record History(Instant at, String action, String actorRole, String actorLoginId, String period,
			BigDecimal beforeValue, BigDecimal afterValue, String reason) {
	}

	record Detail(Unit unit, MeterSettings settings, List<Month> months, List<History> history) {
	}

	/** 결과: 성공이면 detail, 실패면 error */
	record Result(Optional<Detail> detail, Optional<ErrorCode> error) {

		static Result ok(Detail d) {
			return new Result(Optional.of(d), Optional.empty());
		}

		static Result fail(ErrorCode e) {
			return new Result(Optional.empty(), Optional.of(e));
		}
	}

	/** 변경 이력은 최근 것부터 이만큼만 보인다 */
	static final int HISTORY_LIMIT = 50;

	private final JdbcClient jdbc;
	private final ReadingStore store;
	private final AuditLog auditLog;
	private final Clock clock;

	UnitDetailService(JdbcClient jdbc, ReadingStore store, AuditLog auditLog, Clock clock) {
		this.jdbc = jdbc;
		this.store = store;
		this.auditLog = auditLog;
		this.clock = clock;
	}

	/** 세대가 없으면 비어 있다 */
	@Transactional(readOnly = true)
	Optional<Detail> detail(long unitId) {
		return unit(unitId).map(this::detail);
	}

	/**
	 * 대신 적기 또는 고치기. 세대·회차가 없으면 비어 있다(404).
	 * 같은 값이면 아무것도 바꾸지 않는다 (이력도 남기지 않음).
	 */
	@Transactional
	Optional<Result> write(long unitId, LocalDate yearMonth, BigDecimal value, String reason, long adminId) {
		Optional<Unit> unit = unit(unitId);
		Optional<Period> period = store.period(yearMonth);
		if (unit.isEmpty() || period.isEmpty()) {
			return Optional.empty();
		}
		store.lockUnit(unitId);
		MeterSettings settings = store.settings();
		if (!settings.fits(value)) {
			return Optional.of(Result.fail(ErrorCode.INVALID_VALUE));
		}
		String why = reason == null || reason.isBlank() ? null : reason.strip();
		Period p = period.get();
		Optional<Reading> existing = store.reading(unitId, p.id(), true);
		if (existing.isEmpty()) {
			store.insert(unitId, p.id(), value, "ADMIN_PROXY", adminId, Review.NONE);
			auditLog.reading(adminId, Role.ADMIN, Action.PROXY_ENTRY, unitId, null,
					new ReadingSnapshot(p.label(), value, "ADMIN_PROXY"), why);
		}
		else {
			Reading before = existing.get();
			if (why == null) {
				return Optional.of(Result.fail(ErrorCode.REASON_REQUIRED));
			}
			if (before.value().compareTo(value) != 0) {
				store.update(before.id(), value, before.source(), adminId, Review.NONE);
				auditLog.reading(adminId, Role.ADMIN, Action.READING_UPDATE, unitId,
						new ReadingSnapshot(p.label(), settings.display(before.value()), before.source()),
						new ReadingSnapshot(p.label(), value, before.source()), why);
			}
		}
		return Optional.of(Result.ok(detail(unit.get())));
	}

	/** "확인 필요"를 확인 완료로. 세대·회차가 없으면 비어 있다(404) */
	@Transactional
	Optional<Result> resolve(long unitId, LocalDate yearMonth, long adminId) {
		Optional<Unit> unit = unit(unitId);
		Optional<Period> period = store.period(yearMonth);
		if (unit.isEmpty() || period.isEmpty()) {
			return Optional.empty();
		}
		store.lockUnit(unitId);
		Optional<Reading> reading = store.reading(unitId, period.get().id(), true)
			.filter(r -> "NEEDS_REVIEW".equals(r.reviewStatus()));
		if (reading.isEmpty()) {
			return Optional.of(Result.fail(ErrorCode.NOTHING_TO_REVIEW));
		}
		Reading r = reading.get();
		store.resolveReview(r.id(), adminId);
		ReadingSnapshot snapshot = new ReadingSnapshot(period.get().label(), store.settings().display(r.value()),
				r.source());
		auditLog.reading(adminId, Role.ADMIN, Action.READING_REVIEW, unitId, snapshot, snapshot, r.reviewReason());
		return Optional.of(Result.ok(detail(unit.get())));
	}

	private Optional<Unit> unit(long unitId) {
		return jdbc.sql("""
				SELECT u.id, u.building_name, u.unit_no,
				       (SELECT a.login_id FROM account a WHERE a.unit_id = u.id AND a.role = 'RESIDENT' LIMIT 1)
				  FROM unit u WHERE u.id = :id
				""")
			.param("id", unitId)
			.query((rs, i) -> new Unit(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)))
			.optional();
	}

	private Detail detail(Unit unit) {
		MeterSettings settings = store.settings();
		Instant now = clock.instant();
		LocalDate thisMonth = YearMonth.now(clock.withZone(com.ukil.watersystem.config.TimeConfig.ZONE)).atDay(1);
		// 회차마다 이 집의 기록. 쓴 양은 이 집의 바로 앞 기록과의 차이 (빈 달은 건너뜀, D-032)
		List<Month> months = jdbc.sql("""
				SELECT p.id, p.year_month, p.opens_at, p.deadline_at, p.penalty_applied_at,
				       r.value, r.value - lag(r.value) OVER (PARTITION BY r.unit_id ORDER BY p.year_month) AS usage,
				       r.source,
				       coalesce(ua.role = 'ADMIN' AND r.updated_by IS DISTINCT FROM r.created_by, false),
				       r.submitted_at, r.updated_at, r.review_status, r.review_reason
				  FROM reading_period p
				  LEFT JOIN meter_reading r ON r.period_id = p.id AND r.unit_id = :unitId
				  LEFT JOIN account ua ON ua.id = r.updated_by
				 WHERE p.year_month <= :thisMonth
				 ORDER BY p.year_month DESC
				""")
			.param("unitId", unit.id())
			.param("thisMonth", thisMonth)
			.query((rs, i) -> {
				Period p = new Period(rs.getLong(1), rs.getObject(2, LocalDate.class), instant(rs, 3), instant(rs, 4),
						instant(rs, 5));
				String source = rs.getString(8);
				BigDecimal usage = rs.getBigDecimal(7);
				return new Month(p, p.phaseAt(now), settings.display(rs.getBigDecimal(6)),
						usage == null || usage.signum() < 0 ? null : settings.display(usage),
						source == null ? null : WrittenBy.of(source, rs.getBoolean(9)), instant(rs, 10),
						instant(rs, 11), rs.getString(12), rs.getString(13));
			})
			.list();
		List<History> history = jdbc.sql("""
				SELECT l.created_at, l.action, l.actor_role, a.login_id,
				       coalesce(l.after_value ->> 'period', l.before_value ->> 'period'),
				       (l.before_value ->> 'value')::numeric, (l.after_value ->> 'value')::numeric, l.reason
				  FROM audit_log l LEFT JOIN account a ON a.id = l.actor_account_id
				 WHERE l.target_unit_id = :unitId
				 ORDER BY l.created_at DESC, l.id DESC
				 LIMIT :limit
				""")
			.param("unitId", unit.id())
			.param("limit", HISTORY_LIMIT)
			.query((rs, i) -> new History(instant(rs, 1), rs.getString(2), rs.getString(3), rs.getString(4),
					rs.getString(5), settings.display(rs.getBigDecimal(6)), settings.display(rs.getBigDecimal(7)),
					rs.getString(8)))
			.list();
		return new Detail(unit, settings, months, history);
	}

	private static Instant instant(java.sql.ResultSet rs, int column) throws java.sql.SQLException {
		var value = rs.getObject(column, java.time.OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}
}

package com.ukil.watersystem.reading;

import com.ukil.watersystem.config.TimeConfig;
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
 * 한 회차의 전 세대 현황. 경비원 세대 현황(P5)과 관리자 검침 현황(P6)이 함께 쓴다.
 * 468세대를 한 번의 조회로 읽는다: 세대마다 이번 기록과 직전 기록을 옆에 붙인다.
 */
@Service
public class MonthStatusService {

	/**
	 * 세대 한 줄. 기록이 없으면(안 낸 집) value 등이 비어 있다.
	 *
	 * @param previousValue 직전 기록의 값 (D-013). 관리자가 이번 값과 견줘 본다
	 */
	public record UnitStatus(long unitId, String building, String unitNo, BigDecimal value, WrittenBy writtenBy,
			Instant submittedAt, Instant updatedAt, String reviewStatus, String reviewReason,
			BigDecimal previousValue) {

		public boolean submitted() {
			return value != null;
		}

		/** 층: 호수의 앞자리 (501 → 5, 1203 → 12) */
		public int floor() {
			return Integer.parseInt(unitNo) / 100;
		}
	}

	public record MonthStatus(Period period, Period.Phase phase, Instant loadedAt, MeterSettings settings,
			List<UnitStatus> units) {
	}

	private final JdbcClient jdbc;
	private final ReadingStore store;
	private final Clock clock;

	MonthStatusService(JdbcClient jdbc, ReadingStore store, Clock clock) {
		this.jdbc = jdbc;
		this.store = store;
		this.clock = clock;
	}

	/** 이번 달 (아파트 날짜 기준) */
	public LocalDate thisMonth() {
		return YearMonth.now(clock.withZone(TimeConfig.ZONE)).atDay(1);
	}

	/** 회차가 있는 달, 오래된 것부터 (2025-12, 2026-01, …) */
	@Transactional(readOnly = true)
	public List<String> months() {
		return jdbc.sql("SELECT year_month FROM reading_period ORDER BY year_month")
			.query((rs, i) -> YearMonth.from(rs.getObject(1, LocalDate.class)).toString())
			.list();
	}

	/** 회차가 없으면 비어 있다 */
	@Transactional(readOnly = true)
	public Optional<MonthStatus> status(LocalDate yearMonth) {
		Optional<Period> found = store.period(yearMonth);
		if (found.isEmpty()) {
			return Optional.empty();
		}
		Period period = found.get();
		MeterSettings settings = store.settings();
		List<UnitStatus> units = jdbc.sql("""
				SELECT u.id, u.building_name, u.unit_no, r.value, r.source,
				       coalesce(ua.role = 'ADMIN' AND r.updated_by IS DISTINCT FROM r.created_by, false) AS edited_by_admin,
				       r.submitted_at, r.updated_at, r.review_status, r.review_reason, prev.value AS previous_value
				  FROM unit u
				  LEFT JOIN meter_reading r ON r.unit_id = u.id AND r.period_id = :periodId
				  LEFT JOIN account ua ON ua.id = r.updated_by
				  LEFT JOIN LATERAL (
				        SELECT r2.value FROM meter_reading r2 JOIN reading_period p2 ON p2.id = r2.period_id
				         WHERE r2.unit_id = u.id AND p2.year_month < :ym
				         ORDER BY p2.year_month DESC LIMIT 1) prev ON true
				 ORDER BY u.building_name, u.unit_no::int
				""")
			.param("periodId", period.id())
			.param("ym", yearMonth)
			.query((rs, i) -> {
				String source = rs.getString(5);
				return new UnitStatus(rs.getLong(1), rs.getString(2), rs.getString(3),
						settings.display(rs.getBigDecimal(4)),
						source == null ? null : WrittenBy.of(source, rs.getBoolean(6)), ReadingStore.instant(rs, 7),
						ReadingStore.instant(rs, 8), rs.getString(9), rs.getString(10),
						settings.display(rs.getBigDecimal(11)));
			})
			.list();
		Instant now = clock.instant();
		return Optional.of(new MonthStatus(period, period.phaseAt(now), now, settings, units));
	}
}

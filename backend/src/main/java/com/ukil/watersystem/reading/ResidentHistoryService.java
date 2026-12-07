package com.ukil.watersystem.reading;

import com.ukil.watersystem.config.TimeConfig;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 입주민의 한 해 기록 (P4, D-027). 달마다 적은 값, 그달 쓴 양, 누가 적었는지. 조회만 한다.
 *
 * 쓴 양 = 이번 값 − 직전 기록의 값 (D-013). 직전 기록은 같은 세대의 바로 앞 기록이라 해가 바뀌어도(1월 ↔ 작년 12월) 이어지고,
 * 중간에 빈 달이 있으면 그 앞의 기록과 비교한다. 사용량은 저장하지 않고 볼 때마다 계산한다(값을 고쳐도 어긋나지 않게).
 */
@Service
public class ResidentHistoryService {

	/**
	 * 한 달 한 줄. 기록이 없으면 value 등이 비어 있다.
	 *
	 * @param usage 그달 쓴 양. 직전 기록이 없거나 값이 줄었으면(교체·잘못 적음 등) 비어 있다
	 */
	public record Month(LocalDate yearMonth, BigDecimal value, BigDecimal usage, WrittenBy writtenBy,
			boolean needsReview) {
	}

	/** firstYear: 기록을 볼 수 있는 가장 이른 해 (회차가 처음 생긴 해). 회차가 없으면 올해 */
	public record History(String buildingName, String unitNo, int year, int firstYear, int thisYear,
			MeterSettings settings, List<Month> months) {
	}

	private final JdbcClient jdbc;
	private final ReadingStore store;
	private final Clock clock;

	ResidentHistoryService(JdbcClient jdbc, ReadingStore store, Clock clock) {
		this.jdbc = jdbc;
		this.store = store;
		this.clock = clock;
	}

	/** @param year 비어 있으면 올해 */
	@Transactional(readOnly = true)
	public History history(long accountId, Integer year) {
		record UnitRef(long id, String buildingName, String unitNo) {
		}
		UnitRef unit = jdbc.sql("""
				SELECT u.id, u.building_name, u.unit_no FROM account a JOIN unit u ON u.id = a.unit_id WHERE a.id = :id
				""")
			.param("id", accountId)
			.query((rs, i) -> new UnitRef(rs.getLong(1), rs.getString(2), rs.getString(3)))
			.single();

		MeterSettings settings = store.settings();
		LocalDate thisMonth = YearMonth.now(clock.withZone(TimeConfig.ZONE)).atDay(1);
		int thisYear = thisMonth.getYear();
		// 회차가 하나도 없으면(운영 첫날) min 이 비므로 올해로 채운다
		int first = jdbc.sql("SELECT coalesce(min(extract(year FROM year_month))::int, :thisYear) FROM reading_period")
			.param("thisYear", thisYear)
			.query(Integer.class)
			.single();
		int firstYear = Math.min(first, thisYear);
		int shown = year == null ? thisYear : Math.max(firstYear, Math.min(year, thisYear));

		// LAG: 같은 세대의 기록을 달 순서로 늘어놓고 바로 앞 기록의 값을 옆에 붙인다
		List<Month> months = jdbc.sql("""
				WITH rec AS (
				  SELECT p.year_month, r.value, r.source, coalesce(ua.role = 'ADMIN' AND r.updated_by IS DISTINCT FROM r.created_by, false) AS edited_by_admin,
				         r.review_status, lag(r.value) OVER (ORDER BY p.year_month) AS prev
				    FROM meter_reading r
				    JOIN reading_period p ON p.id = r.period_id
				    LEFT JOIN account ua ON ua.id = r.updated_by
				   WHERE r.unit_id = :unitId
				)
				SELECT p.year_month, rec.value, rec.prev, rec.source, rec.edited_by_admin, rec.review_status
				  FROM reading_period p
				  LEFT JOIN rec ON rec.year_month = p.year_month
				 WHERE p.year_month >= :from AND p.year_month < :to AND p.year_month <= :thisMonth
				 ORDER BY p.year_month
				""")
			.param("unitId", unit.id())
			.param("from", LocalDate.of(shown, 1, 1))
			.param("to", LocalDate.of(shown + 1, 1, 1))
			.param("thisMonth", thisMonth)
			.query((rs, i) -> {
				BigDecimal value = rs.getBigDecimal(2);
				BigDecimal prev = rs.getBigDecimal(3);
				String source = rs.getString(4);
				BigDecimal usage = value == null || prev == null || value.compareTo(prev) < 0 ? null
						: settings.display(value.subtract(prev));
				return new Month(rs.getObject(1, LocalDate.class), settings.display(value), usage,
						source == null ? null : WrittenBy.of(source, rs.getBoolean(5)),
						"NEEDS_REVIEW".equals(rs.getString(6)));
			})
			.list();
		return new History(unit.buildingName(), unit.unitNo(), shown, firstYear, thisYear, settings, months);
	}
}

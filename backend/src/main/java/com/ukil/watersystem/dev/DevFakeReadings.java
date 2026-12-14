package com.ukil.watersystem.dev;

import com.ukil.watersystem.reading.PenaltyRule;
import java.sql.Types;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 데모용 가짜 검침 기록 (D-027, D-030). dev 프로필에서만 실행되며 운영에서는 이 클래스가 아예 동작하지 않는다.
 * 세대·계정(DevFakeData)이 만들어진 뒤에 실행된다(@Order).
 *
 * 만드는 것
 * - 회차 13개: 12달 전(기준값 달)부터 이번 달까지. 매달 설정의 입력 시작일 ~ 기한, 자동 부과는 기한 며칠 뒤.
 * - 첫 회차는 모든 세대에 기준값(BASELINE, 관리사무소가 엑셀로 넣은 값이라는 뜻).
 * - 자동 부과까지 끝난 지난 회차는 모든 세대에 기록이 있다: 대부분 입주민(RESIDENT), 종이로 내는 집은 관리사무소가 대신(ADMIN_PROXY),
 *   안 낸 집은 자동 부과(PENALTY, 직전 값 + 가산량). 부과 뒤 실제 값이 더 작아 "확인 필요"가 된 기록은 관리자가 확인을 마친 상태(RESOLVED).
 * - 이번 회차(아직 부과 전)는 낸 집과 안 낸 집이 섞여 있다. 동마다 제출률이 다르고, 지난달보다 작게 적힌 값은 "확인 필요"(NEEDS_REVIEW)다.
 *
 * 회차가 하나라도 있으면 아무것도 하지 않는다(서버를 여러 번 켜도 중복되지 않음). 처음부터 다시 만들려면 DB 를 비운다(README 참고).
 * 같은 날 만들면 늘 같은 결과가 나오도록 난수의 시작값을 고정했다. 기준일은 처음 만든 날(오늘)이다.
 * 실제 입주민 정보가 아닌 가짜 데이터다.
 */
@Component
@Profile({ "dev", "demo" })
@Order(3)
class DevFakeReadings implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DevFakeReadings.class);

	static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	/** 기준값 달이 이번 달보다 몇 달 전인지. 12 → 회차 13개 */
	static final int HISTORY_MONTHS = 12;

	/** 설정이 비어 있을 때 넣는 가짜 값 (D-030). 관리자가 이미 정한 값은 바꾸지 않는다. */
	static final int FAKE_OPEN_DAY = 1;
	static final int FAKE_DEADLINE_DAY = 10;
	static final int FAKE_PENALTY_AFTER_DAYS = 3;
	static final int FAKE_PENALTY_AMOUNT = 30;

	/**
	 * 시연은 아무 날에나 한다 (D-041). 이번 달 기한이 이미 지났으면 이번 달만 기한을 "오늘 + 며칠"로 늦춰,
	 * 언제 켜도 입주민이 숫자를 적는 장면(D-014)을 보여 줄 수 있게 한다. 지난달들과 설정 값(기한 10일)은 그대로다.
	 */
	static final int DEMO_DAYS_LEFT = 3;

	/** 이번 달(부과 전) 동별 제출률. 동마다 차이가 나야 "어느 동부터 돌지"가 보인다. 전체 약 58% */
	static final Map<String, Double> CURRENT_SUBMIT_RATE = Map.of(
			"가", 0.85, "나", 0.70, "다", 0.65, "라", 0.55, "마", 0.45, "바", 0.35);

	/** 지난달들에 자동 부과되는 비율, 종이로 내는 집 비율, 이번 달 잘못 적은(작게 적은) 비율 */
	static final double PAST_PENALTY_RATE = 0.03;
	static final double PAPER_HOUSEHOLD_RATE = 0.03;
	static final double CURRENT_TYPO_RATE = 0.02;

	/** 몇 달째 연달아 안 내서 부과가 쌓이는 집 수 (D-015 누적을 보여 주려고) */
	static final int CHRONIC_COUNT = 3;
	static final int CHRONIC_MONTHS = 3;

	/** 시험용 계정의 이번 달 상태: P3 를 시험하기 좋게 고정한다 */
	static final Set<String> TEST_SUBMITTED = Set.of("na201");
	static final Set<String> TEST_NOT_SUBMITTED = Set.of("ga501", "da301");

	private static final long SEED = 20261205L;

	private final JdbcTemplate jdbc;

	DevFakeReadings(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		fillEmptySettings();

		Settings settings = loadSettings();
		ZonedDateTime now = ZonedDateTime.now(ZONE);

		Integer existing = jdbc.queryForObject("SELECT count(*) FROM reading_period", Integer.class);
		if (existing != null && existing > 0) {
			log.info("가짜 검침 기록: 회차가 이미 {}개 있어 건너뜀", existing);
			keepCurrentPeriodOpen(settings, now); // 이어서 켤 때(--keep)도 오늘 적을 수 있게
			return;
		}

		List<Period> periods = createPeriods(settings, now);
		List<UnitRow> units = jdbc.query("""
				SELECT u.id, u.building_name, u.unit_no, a.id AS account_id, a.login_id
				  FROM unit u
				  LEFT JOIN account a ON a.unit_id = u.id
				 ORDER BY u.building_name, u.unit_no::int
				""", (rs, i) -> new UnitRow(rs.getLong(1), rs.getString(2), rs.getString(3),
				(Long) rs.getObject(4), rs.getString(5)));
		Long adminId = jdbc.queryForObject(
				"SELECT id FROM account WHERE role = 'ADMIN' ORDER BY id LIMIT 1", Long.class);

		List<Object[]> rows = generate(settings, periods, units, adminId, now);
		jdbc.batchUpdate("""
				INSERT INTO meter_reading (unit_id, period_id, value, source, created_by, updated_by,
				                           submitted_at, updated_at, review_status, review_reason, reviewed_by, reviewed_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""", rows, new int[] { Types.BIGINT, Types.BIGINT, Types.NUMERIC, Types.VARCHAR, Types.BIGINT,
				Types.BIGINT, Types.TIMESTAMP_WITH_TIMEZONE, Types.TIMESTAMP_WITH_TIMEZONE, Types.VARCHAR,
				Types.VARCHAR, Types.BIGINT, Types.TIMESTAMP_WITH_TIMEZONE });

		log.info("가짜 검침 기록 준비됨: 회차 {}개({} ~ {}), 기록 {}건", periods.size(),
				periods.getFirst().yearMonth(), periods.getLast().yearMonth(), rows.size());
	}

	// ---- 설정 ----

	record Settings(int openDay, int deadlineDay, int penaltyAmount, int penaltyAfterDays, int digits) {
	}

	/** 기한·부과 규칙이 비어 있으면 가짜 값을 넣는다. 화면에 "○일까지", "자동 부과 예정일"을 보여 주려면 필요하다. */
	private void fillEmptySettings() {
		jdbc.update("""
				UPDATE apartment_setting
				   SET submission_open_day     = COALESCE(submission_open_day, ?),
				       submission_deadline_day = COALESCE(submission_deadline_day, ?),
				       penalty_enabled         = CASE WHEN penalty_amount IS NULL THEN TRUE ELSE penalty_enabled END,
				       penalty_amount          = COALESCE(penalty_amount, ?),
				       penalty_after_days      = COALESCE(penalty_after_days, ?)
				 WHERE id = 1
				   AND (submission_open_day IS NULL OR submission_deadline_day IS NULL
				        OR penalty_amount IS NULL OR penalty_after_days IS NULL)
				""", FAKE_OPEN_DAY, FAKE_DEADLINE_DAY, FAKE_PENALTY_AMOUNT, FAKE_PENALTY_AFTER_DAYS);
	}

	private Settings loadSettings() {
		return jdbc.queryForObject("""
				SELECT submission_open_day, submission_deadline_day, penalty_amount, penalty_after_days, meter_digits
				  FROM apartment_setting WHERE id = 1
				""", (rs, i) -> new Settings(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)));
	}

	// ---- 회차 ----

	/**
	 * @param penaltyAt 자동 부과 시각 (기한 + 며칠, 새벽 3시)
	 * @param closed    자동 부과까지 끝나 모든 세대에 기록이 있는 회차
	 */
	record Period(long id, YearMonth yearMonth, OffsetDateTime opensAt, OffsetDateTime deadlineAt,
			OffsetDateTime penaltyAt, boolean baseline, boolean closed) {
	}

	private List<Period> createPeriods(Settings s, ZonedDateTime now) {
		YearMonth current = YearMonth.from(now);
		List<Period> periods = new ArrayList<>();
		for (int back = HISTORY_MONTHS; back >= 0; back--) {
			YearMonth ym = current.minusMonths(back);
			OffsetDateTime opensAt = ym.atDay(s.openDay()).atStartOfDay(ZONE).toOffsetDateTime();
			LocalDate deadline = demoDeadline(ym, s.deadlineDay(), now.toLocalDate());
			OffsetDateTime deadlineAt = endOfDay(deadline);
			OffsetDateTime penaltyAt = deadline.plusDays(s.penaltyAfterDays()).atTime(3, 0).atZone(ZONE)
				.toOffsetDateTime();
			boolean baseline = back == HISTORY_MONTHS;
			boolean closed = !baseline && now.toOffsetDateTime().isAfter(penaltyAt);
			Long id = jdbc.queryForObject("""
					INSERT INTO reading_period (year_month, opens_at, deadline_at, penalty_applied_at)
					VALUES (?, ?, ?, ?) RETURNING id
					""", Long.class, ym.atDay(1), opensAt, deadlineAt, closed ? penaltyAt : null);
			periods.add(new Period(id, ym, opensAt, deadlineAt, penaltyAt, baseline, closed));
		}
		return periods;
	}

	/**
	 * 그달 기한 날짜. 지난달들은 설정대로(10일), 이번 달은 기한이 이미 지났으면 오늘 + {@link #DEMO_DAYS_LEFT}일
	 * (그달 마지막 날을 넘지 않음)로 늦춘다.
	 */
	static LocalDate demoDeadline(YearMonth ym, int deadlineDay, LocalDate today) {
		LocalDate regular = ym.atDay(deadlineDay);
		if (!YearMonth.from(today).equals(ym) || !today.isAfter(regular)) {
			return regular;
		}
		LocalDate later = today.plusDays(DEMO_DAYS_LEFT);
		return later.isAfter(ym.atEndOfMonth()) ? ym.atEndOfMonth() : later;
	}

	/** "10일까지" = 10일 23:59:59 까지 */
	private static OffsetDateTime endOfDay(LocalDate date) {
		return date.atTime(LocalTime.of(23, 59, 59)).atZone(ZONE).toOffsetDateTime();
	}

	/**
	 * 이미 만든 가짜 기록을 이어 쓸 때: 이번 달 회차가 아직 부과 전인데 기한이 지났으면 기한을 늦춘다.
	 * 적어 둔 숫자는 건드리지 않는다.
	 */
	private void keepCurrentPeriodOpen(Settings s, ZonedDateTime now) {
		YearMonth current = YearMonth.from(now);
		OffsetDateTime deadlineAt = endOfDay(demoDeadline(current, s.deadlineDay(), now.toLocalDate()));
		int changed = jdbc.update("""
				UPDATE reading_period SET deadline_at = ?
				 WHERE year_month = ? AND penalty_applied_at IS NULL AND deadline_at < ?
				""", deadlineAt, current.atDay(1), deadlineAt);
		if (changed > 0) {
			log.info("가짜 검침 기록: 시연을 위해 이번 달 기한을 {}로 늦춤", deadlineAt.toLocalDate());
		}
	}

	// ---- 검침 기록 ----

	record UnitRow(long id, String building, String unitNo, Long accountId, String loginId) {
	}

	/** 세대마다 정해 두는 성향 */
	private record Household(int baseUsage, boolean paper, boolean chronic, boolean testAccount) {
	}

	/**
	 * 세대마다 "실제 계량기 숫자"를 따로 굴리고, 그달 어떻게 적혔는지(직접·대신·자동 부과·잘못 적음)를 정한다.
	 * 자동 부과는 실제 숫자가 아니라 직전에 적힌 값 + 가산량이라, 다음 달 실제 값이 더 작으면 "확인 필요"가 생긴다(실제로도 생기는 일).
	 */
	List<Object[]> generate(Settings s, List<Period> periods, List<UnitRow> units, Long adminId, ZonedDateTime now) {
		Random rnd = new Random(SEED);
		int maxValue = (int) Math.pow(10, s.digits()); // 4자리면 10000 (0 ~ 9999)
		List<Period> closedPeriods = periods.stream().filter(Period::closed).toList();
		List<Period> chronicPeriods = closedPeriods.subList(Math.max(0, closedPeriods.size() - CHRONIC_MONTHS),
				closedPeriods.size());

		// 연달아 안 내는 집: 시험 계정이 아닌 집 중에서 고른다
		List<UnitRow> candidates = units.stream().filter(u -> !isTestAccount(u)).toList();
		Set<Long> chronicIds = new HashSet<>();
		while (chronicIds.size() < Math.min(CHRONIC_COUNT, candidates.size())) {
			chronicIds.add(candidates.get(rnd.nextInt(candidates.size())).id());
		}

		List<Object[]> rows = new ArrayList<>();
		for (UnitRow unit : units) {
			boolean test = isTestAccount(unit);
			Household h = new Household(6 + rnd.nextInt(17), !test && rnd.nextDouble() < PAPER_HOUSEHOLD_RATE,
					chronicIds.contains(unit.id()), test);
			int meter = 300 + rnd.nextInt(5700); // 기준값: 몇 년 쓴 계량기
			int lastValue = -1;

			for (Period p : periods) {
				if (p.baseline()) {
					rows.add(row(unit, p, meter, "BASELINE", adminId, p.deadlineAt(), "NONE", null, null, null));
					lastValue = meter;
					continue;
				}
				meter = (meter + monthlyUsage(h, p.yearMonth(), rnd)) % maxValue;

				String source;
				int value = meter;
				OffsetDateTime at;
				if (p.closed()) {
					if (!test && (h.chronic() && chronicPeriods.contains(p) || rnd.nextDouble() < PAST_PENALTY_RATE)) {
						source = "PENALTY";
					}
					else {
						source = h.paper() ? "ADMIN_PROXY" : "RESIDENT";
					}
				}
				else {
					if (!submittedThisMonth(unit, rnd)) {
						continue; // 아직 안 낸 집
					}
					source = h.paper() ? "ADMIN_PROXY" : "RESIDENT";
					// 몇 집은 자릿수를 잘못 읽어 지난달보다 작게 적었다
					if (!test && "RESIDENT".equals(source) && rnd.nextDouble() < CURRENT_TYPO_RATE && meter >= 300) {
						value = meter - 100 * (1 + rnd.nextInt(2));
					}
				}

				String reason = null;
				if ("PENALTY".equals(source)) {
					PenaltyRule.Result penalty = PenaltyRule.apply(lastValue, s.penaltyAmount(), s.digits());
					value = penalty.value();
					if (penalty.rolledOver()) {
						reason = "ROLLOVER"; // 계량기처럼 0부터 다시 셌다 (D-015)
					}
					at = p.penaltyAt();
				}
				else {
					at = submittedAt(p, source, now, rnd);
				}
				if (reason == null && value < lastValue) {
					reason = "DECREASED"; // 지난달보다 작음: 막지 않고 표시만 (D-012)
				}

				// 지난 회차의 "확인 필요"는 관리자가 확인을 마쳤고, 이번 회차는 아직 확인 전이다
				String status = reason == null ? "NONE" : (p.closed() ? "RESOLVED" : "NEEDS_REVIEW");
				OffsetDateTime reviewedAt = null;
				if ("RESOLVED".equals(status)) {
					OffsetDateTime checked = p.penaltyAt().plusDays(1 + rnd.nextInt(3));
					reviewedAt = checked.isAfter(now.toOffsetDateTime()) ? now.toOffsetDateTime() : checked;
				}
				Long createdBy = switch (source) {
					case "RESIDENT" -> unit.accountId();
					case "ADMIN_PROXY" -> adminId;
					default -> null; // 자동 부과는 계정이 없다
				};
				rows.add(row(unit, p, value, source, createdBy, at, status, reason,
						reviewedAt == null ? null : adminId, reviewedAt));
				lastValue = value;
			}
		}
		return rows;
	}

	/** meter_reading 한 줄. 처음 적은 사람이 곧 마지막으로 고친 사람이고, 적은 시각이 곧 고친 시각이다. */
	private static Object[] row(UnitRow unit, Period p, int value, String source, Long by, OffsetDateTime at,
			String status, String reason, Long reviewedBy, OffsetDateTime reviewedAt) {
		return new Object[] { unit.id(), p.id(), value, source, by, by, at, at, status, reason, reviewedBy,
				reviewedAt };
	}

	/** 한 달 쓴 양(m³). 세대마다 평소 양이 있고, 여름(7·8월)에는 조금 더 쓴다. */
	private static int monthlyUsage(Household h, YearMonth ym, Random rnd) {
		double season = (ym.getMonthValue() == 7 || ym.getMonthValue() == 8) ? 1.2 : 1.0;
		return (int) Math.round(h.baseUsage() * season * (0.75 + 0.5 * rnd.nextDouble()));
	}

	private static boolean isTestAccount(UnitRow u) {
		return u.loginId() != null && (TEST_SUBMITTED.contains(u.loginId()) || TEST_NOT_SUBMITTED.contains(u.loginId()));
	}

	private static boolean submittedThisMonth(UnitRow u, Random rnd) {
		double r = rnd.nextDouble(); // 시험 계정도 난수를 한 번 써서 다른 집의 결과가 흔들리지 않게 한다
		if (u.loginId() != null && TEST_SUBMITTED.contains(u.loginId())) {
			return true;
		}
		if (u.loginId() != null && TEST_NOT_SUBMITTED.contains(u.loginId())) {
			return false;
		}
		return r < CURRENT_SUBMIT_RATE.getOrDefault(u.building(), 0.6);
	}

	/** 낸 시각: 입주민은 시작일 아침부터 기한(또는 지금) 사이, 대신 적기는 종이를 걷은 뒤(시작 이틀 뒤부터) */
	private static OffsetDateTime submittedAt(Period p, String source, ZonedDateTime now, Random rnd) {
		OffsetDateTime end = p.deadlineAt().isBefore(now.toOffsetDateTime()) ? p.deadlineAt()
				: now.toOffsetDateTime().minusMinutes(10);
		OffsetDateTime start = p.opensAt().plusHours("ADMIN_PROXY".equals(source) ? 48 + 9 : 7);
		if (!start.isBefore(end)) {
			start = p.opensAt();
		}
		long seconds = Duration.between(start, end).getSeconds();
		return start.plusSeconds((long) (rnd.nextDouble() * seconds));
	}
}

package com.ukil.watersystem.dev;

import static org.assertj.core.api.Assertions.assertThat;

import com.ukil.watersystem.TestcontainersConfiguration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * dev 프로필의 데모용 가짜 데이터 (D-027, D-029, D-030).
 * 서버가 켜질 때 이미 한 번 만들어진 상태에서 시작한다. 이 테스트는 자기 전용 DB(dev 프로필 컨텍스트)를 쓴다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("dev")
class DevFakeDataTests {

	@Autowired
	JdbcClient jdbc;

	@Autowired
	DevFakeAccounts fakeAccounts;

	@Autowired
	DevFakeData fakeData;

	@Autowired
	DevFakeReadings fakeReadings;

	@Test
	@DisplayName("468세대가 동마다 6층, 가·나·다는 층마다 12호, 라·마·바는 층마다 14호로 생기고 세대마다 입주민 계정이 있다")
	void unitsAndAccounts() {
		Map<String, Long> perBuilding = jdbc.sql("SELECT building_name, count(*) FROM unit GROUP BY building_name")
			.query((rs, i) -> Map.entry(rs.getString(1), rs.getLong(2)))
			.list()
			.stream()
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		assertThat(perBuilding).containsExactlyInAnyOrderEntriesOf(
				Map.of("가", 72L, "나", 72L, "다", 72L, "라", 84L, "마", 84L, "바", 84L));

		assertThat(count("SELECT count(*) FROM unit WHERE building_name = '가' AND unit_no IN ('101', '612')")).isEqualTo(2);
		assertThat(count("SELECT count(*) FROM unit WHERE building_name = '라' AND unit_no = '614'")).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM unit WHERE unit_no::int / 100 NOT BETWEEN 1 AND 6")).isZero();

		assertThat(count("SELECT count(*) FROM account WHERE role = 'RESIDENT'")).isEqualTo(468);
		assertThat(count("SELECT count(*) FROM account a JOIN unit u ON u.id = a.unit_id WHERE a.login_id = 'ba614' AND u.building_name = '바'"))
			.isEqualTo(1);
		// 기존 시험용 계정은 그대로: da301 은 비밀번호를 바꿔야 하는 계정이다
		assertThat(jdbc.sql("SELECT must_change_password FROM account WHERE login_id = 'da301'").query(Boolean.class).single())
			.isTrue();
		assertThat(count("SELECT count(*) FROM account WHERE must_change_password")).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM account WHERE login_id IN ('guard1', 'admin1')")).isEqualTo(2);
	}

	@Test
	@DisplayName("13개 회차: 첫 회차는 기준값, 부과가 끝난 회차는 모든 세대에 기록, 이번 회차는 낸 집과 안 낸 집이 섞인다")
	void periodsAndReadings() {
		assertThat(count("SELECT count(*) FROM reading_period")).isEqualTo(13);

		// 첫 회차: 모든 세대 기준값
		assertThat(count("""
				SELECT count(*) FROM meter_reading r
				  JOIN reading_period p ON p.id = r.period_id
				 WHERE p.year_month = (SELECT min(year_month) FROM reading_period) AND r.source = 'BASELINE'
				""")).isEqualTo(468);
		assertThat(count("SELECT count(*) FROM meter_reading WHERE source = 'BASELINE'")).isEqualTo(468);

		// 부과가 끝난 회차는 모든 세대에 기록이 있고, 자동 부과·대신 적기 사례가 있다
		List<Long> closedCounts = jdbc.sql("""
				SELECT count(r.id) FROM reading_period p LEFT JOIN meter_reading r ON r.period_id = p.id
				 WHERE p.penalty_applied_at IS NOT NULL GROUP BY p.id
				""").query(Long.class).list();
		assertThat(closedCounts).hasSizeGreaterThanOrEqualTo(11).allMatch(n -> n == 468);
		assertThat(count("SELECT count(*) FROM meter_reading WHERE source = 'PENALTY'")).isPositive();
		assertThat(count("SELECT count(*) FROM meter_reading WHERE source = 'ADMIN_PROXY'")).isPositive();
		// 자동 부과에는 적은 계정이 없다
		assertThat(count("SELECT count(*) FROM meter_reading WHERE source = 'PENALTY' AND created_by IS NOT NULL")).isZero();

		// 모든 값은 계량기 4자리 안
		assertThat(count("SELECT count(*) FROM meter_reading WHERE value > 9999 OR value <> trunc(value)")).isZero();
	}

	@Test
	@DisplayName("부과 전인 이번 회차: 일부만 냈고, 확인 필요(작아짐)가 있으며, ga501 은 안 냈고 na201 은 냈다")
	void currentPeriod() {
		long currentPeriodId = jdbc.sql("SELECT id FROM reading_period ORDER BY year_month DESC LIMIT 1")
			.query(Long.class).single();
		boolean penaltyApplied = jdbc.sql("SELECT penalty_applied_at IS NOT NULL FROM reading_period WHERE id = :id")
			.param("id", currentPeriodId).query(Boolean.class).single();
		if (penaltyApplied) {
			return; // 그달 부과일 뒤에 처음 만든 DB 라면 이번 회차도 다 찬 상태다
		}

		// 언제 켜도 오늘 적을 수 있다 (D-041)
		assertThat(jdbc.sql("SELECT deadline_at >= now() FROM reading_period WHERE id = :id")
			.param("id", currentPeriodId).query(Boolean.class).single()).isTrue();

		long submitted = countIn(currentPeriodId, "");
		assertThat(submitted).isBetween(150L, 400L);
		assertThat(countIn(currentPeriodId, "AND r.source = 'PENALTY'")).isZero();
		assertThat(countIn(currentPeriodId, "AND r.review_status = 'NEEDS_REVIEW' AND r.review_reason = 'DECREASED'"))
			.isPositive();
		assertThat(countIn(currentPeriodId, "AND a.login_id IN ('ga501', 'da301')")).isZero();
		assertThat(countIn(currentPeriodId, "AND a.login_id = 'na201' AND r.source = 'RESIDENT'")).isEqualTo(1);
	}

	@Test
	@DisplayName("다시 실행해도(서버를 다시 켜도) 세대·계정·회차·기록이 늘지 않는다")
	void runAgainDoesNotDuplicate() throws Exception {
		List<Long> before = snapshot();

		fakeAccounts.run(null);
		fakeData.run(null);
		fakeReadings.run(null);

		assertThat(snapshot()).isEqualTo(before);
	}

	private List<Long> snapshot() {
		return List.of(count("SELECT count(*) FROM unit"), count("SELECT count(*) FROM account"),
				count("SELECT count(*) FROM reading_period"), count("SELECT count(*) FROM meter_reading"));
	}

	private long countIn(long periodId, String condition) {
		return jdbc.sql("""
				SELECT count(*) FROM meter_reading r JOIN account a ON a.unit_id = r.unit_id
				 WHERE r.period_id = :id %s
				""".formatted(condition)).param("id", periodId).query(Long.class).single();
	}

	private long count(String sql) {
		return jdbc.sql(sql).query(Long.class).single();
	}
}

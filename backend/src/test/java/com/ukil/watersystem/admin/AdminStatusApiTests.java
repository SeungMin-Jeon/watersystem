package com.ukil.watersystem.admin;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ukil.watersystem.TestcontainersConfiguration;
import com.ukil.watersystem.config.TimeConfig;
import com.ukil.watersystem.support.ApiClient;
import com.ukil.watersystem.support.TestData;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 관리자 검침 현황 API (P6).
 * 지난달: 101호 1000, 102호 2000, 201호 자동 부과 530. 이번 달: 101호 1012(냄), 102호 1990(작아짐, 확인 필요), 201호 안 냄.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AdminStatusApiTests {

	private static final String PATH = "/api/admin/status";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	TestData data;

	YearMonth thisMonth = YearMonth.now(TimeConfig.ZONE);

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc, passwordEncoder);
		long u101 = data.resident("ga101", "가", "101");
		long u102 = data.resident("ga102", "가", "102");
		long u201 = data.resident("ga201", "가", "201");
		data.staff("guard1", "GUARD");
		data.staff("admin1", "ADMIN");
		Instant now = Instant.now();
		long last = data.period(thisMonth.minusMonths(1).atDay(1), now.minus(Duration.ofDays(40)),
				now.minus(Duration.ofDays(30)));
		data.reading(u101, last, 1000, "RESIDENT", data.accountId("ga101"));
		data.reading(u102, last, 2000, "RESIDENT", data.accountId("ga102"));
		data.reading(u201, last, 530, "PENALTY", null);
		long current = data.period(thisMonth.atDay(1), now.minus(Duration.ofDays(2)), now.plus(Duration.ofDays(5)));
		data.reading(u101, current, 1012, "RESIDENT", data.accountId("ga101"));
		long r102 = data.reading(u102, current, 1990, "RESIDENT", data.accountId("ga102"));
		jdbc.sql("UPDATE meter_reading SET review_status = 'NEEDS_REVIEW', review_reason = 'DECREASED' WHERE id = :id")
			.param("id", r102)
			.update();
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	@Test
	@DisplayName("이번 달 전 세대: 이번 값, 지난 값, 쓴 양, 확인 필요, 회차가 있는 달 목록")
	void thisMonth() throws Exception {
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.get(PATH)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.yearMonth").value(thisMonth.toString()))
			.andExpect(jsonPath("$.months.length()").value(2))
			.andExpect(jsonPath("$.phase").value("OPEN"))
			.andExpect(jsonPath("$.units.length()").value(3))
			.andExpect(jsonPath("$.units[0].unitNo").value("101"))
			.andExpect(jsonPath("$.units[0].unitId").isNumber())
			.andExpect(jsonPath("$.units[0].value").value(1012))
			.andExpect(jsonPath("$.units[0].previousValue").value(1000))
			.andExpect(jsonPath("$.units[0].usage").value(12))
			.andExpect(jsonPath("$.units[0].needsReview").value(false))
			// 작아진 값: 쓴 양은 비우고 확인 필요로 보인다
			.andExpect(jsonPath("$.units[1].usage").isEmpty())
			.andExpect(jsonPath("$.units[1].needsReview").value(true))
			.andExpect(jsonPath("$.units[1].reviewReason").value("DECREASED"))
			// 안 낸 집도 지난 값(자동 부과 값)은 보인다
			.andExpect(jsonPath("$.units[2].value").isEmpty())
			.andExpect(jsonPath("$.units[2].previousValue").value(530));
	}

	@Test
	@DisplayName("지난달을 고르면 그달 기록을 보고, 자동 부과는 '자동으로 적힘'이다")
	void lastMonth() throws Exception {
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.get(PATH + "?month=" + thisMonth.minusMonths(1))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.phase").value("CLOSED"))
			.andExpect(jsonPath("$.units[2].value").value(530))
			.andExpect(jsonPath("$.units[2].writtenBy").value("AUTO"))
			.andExpect(jsonPath("$.units[0].previousValue").isEmpty());
	}

	@Test
	@DisplayName("회차가 없는 달은 빈 목록, 잘못된 달 모양은 400")
	void noPeriodOrBadMonth() throws Exception {
		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		admin.get(PATH + "?month=2001-01")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.phase").isEmpty())
			.andExpect(jsonPath("$.units.length()").value(0))
			.andExpect(jsonPath("$.months.length()").value(2));
		admin.get(PATH + "?month=12월").andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("관리자만 볼 수 있다: 경비원·입주민은 403")
	void onlyAdmin() throws Exception {
		ApiClient.login(mvc, "guard1", TestData.PASSWORD).get(PATH).andExpect(status().isForbidden());
		ApiClient.login(mvc, "ga101", TestData.PASSWORD).get(PATH).andExpect(status().isForbidden());
	}
}

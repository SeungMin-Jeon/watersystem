package com.ukil.watersystem.guard;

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

/** 경비원 세대 현황 API (P5). 가동 101호(냄), 가동 102호·201호(안 냄)의 가짜 데이터. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class GuardStatusApiTests {

	private static final String PATH = "/api/guard/status";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	TestData data;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc, passwordEncoder);
		long u101 = data.resident("ga101", "가", "101");
		data.resident("ga102", "가", "102");
		data.resident("ga201", "가", "201");
		data.staff("guard1", "GUARD");
		data.staff("admin1", "ADMIN");
		Instant now = Instant.now();
		long period = data.period(YearMonth.now(TimeConfig.ZONE).atDay(1), now.minus(Duration.ofDays(2)),
				now.plus(Duration.ofDays(5)));
		data.reading(u101, period, 1234, "RESIDENT", data.accountId("ga101"));
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	@Test
	@DisplayName("경비원은 이번 달 전 세대를 호수 순서로, 낸 집은 값과 시각까지 본다")
	void guardSeesAllUnits() throws Exception {
		ApiClient.login(mvc, "guard1", TestData.PASSWORD)
			.get(PATH)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.phase").value("OPEN"))
			.andExpect(jsonPath("$.units.length()").value(3))
			.andExpect(jsonPath("$.units[0].unitNo").value("101"))
			.andExpect(jsonPath("$.units[0].floor").value(1))
			.andExpect(jsonPath("$.units[0].value").value(1234))
			.andExpect(jsonPath("$.units[0].writtenBy").value("RESIDENT"))
			.andExpect(jsonPath("$.units[0].submittedAt").isNotEmpty())
			.andExpect(jsonPath("$.units[1].value").isEmpty())
			.andExpect(jsonPath("$.units[2].floor").value(2))
			// 경비원에게는 관리용 정보(직전 값, 확인 필요)를 보내지 않는다
			.andExpect(jsonPath("$.units[0].previousValue").doesNotExist());
	}

	@Test
	@DisplayName("관리자도 볼 수 있고, 입주민은 볼 수 없다")
	void access() throws Exception {
		ApiClient.login(mvc, "admin1", TestData.PASSWORD).get(PATH).andExpect(status().isOk());
		ApiClient.login(mvc, "ga102", TestData.PASSWORD).get(PATH).andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("이번 달 회차가 없으면 빈 목록을 준다")
	void noPeriod() throws Exception {
		jdbc.sql("DELETE FROM meter_reading").update();
		jdbc.sql("DELETE FROM reading_period").update();
		ApiClient.login(mvc, "guard1", TestData.PASSWORD)
			.get(PATH)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.phase").isEmpty())
			.andExpect(jsonPath("$.units.length()").value(0));
	}
}

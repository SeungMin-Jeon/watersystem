package com.ukil.watersystem.admin;

import static org.assertj.core.api.Assertions.assertThat;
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
 * 관리자 세대 상세 API (P7). 가동 101호: 지난달 1000(입주민), 이번 달 990(작아짐, 확인 필요). 가동 102호: 이번 달 안 냄.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class UnitDetailApiTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	TestData data;

	YearMonth thisMonth = YearMonth.now(TimeConfig.ZONE);

	long u101;

	long u102;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc, passwordEncoder);
		u101 = data.resident("ga101", "가", "101");
		u102 = data.resident("ga102", "가", "102");
		data.staff("admin1", "ADMIN");
		data.staff("guard1", "GUARD");
		Instant now = Instant.now();
		long last = data.period(thisMonth.minusMonths(1).atDay(1), now.minus(Duration.ofDays(40)),
				now.minus(Duration.ofDays(30)));
		long current = data.period(thisMonth.atDay(1), now.minus(Duration.ofDays(2)), now.plus(Duration.ofDays(5)));
		data.reading(u101, last, 1000, "RESIDENT", data.accountId("ga101"));
		long r = data.reading(u101, current, 990, "RESIDENT", data.accountId("ga101"));
		jdbc.sql("UPDATE meter_reading SET review_status = 'NEEDS_REVIEW', review_reason = 'DECREASED' WHERE id = :id")
			.param("id", r)
			.update();
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	private String path(long unitId) {
		return "/api/admin/units/" + unitId;
	}

	private String reading(long unitId, YearMonth month) {
		return path(unitId) + "/readings/" + month;
	}

	@Test
	@DisplayName("달마다 기록을 최근 달부터 보고, 입주민 아이디도 보인다")
	void detail() throws Exception {
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.get(path(u101))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.building").value("가"))
			.andExpect(jsonPath("$.unitNo").value("101"))
			.andExpect(jsonPath("$.residentLoginId").value("ga101"))
			.andExpect(jsonPath("$.months.length()").value(2))
			.andExpect(jsonPath("$.months[0].yearMonth").value(thisMonth.toString()))
			.andExpect(jsonPath("$.months[0].value").value(990))
			.andExpect(jsonPath("$.months[0].usage").isEmpty())
			.andExpect(jsonPath("$.months[0].reviewStatus").value("NEEDS_REVIEW"))
			.andExpect(jsonPath("$.months[1].writtenBy").value("RESIDENT"))
			.andExpect(jsonPath("$.history.length()").value(0));
	}

	@Test
	@DisplayName("기록이 없는 달에 적으면 대신 적기: 관리사무소가 대신 적음으로 보이고 이력에 남는다")
	void proxyEntry() throws Exception {
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.put(reading(u102, thisMonth), "{\"value\": 1500, \"reason\": \"종이로 받음\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.months[0].value").value(1500))
			.andExpect(jsonPath("$.months[0].writtenBy").value("OFFICE_PROXY"))
			.andExpect(jsonPath("$.history[0].action").value("PROXY_ENTRY"))
			.andExpect(jsonPath("$.history[0].actorLoginId").value("admin1"))
			.andExpect(jsonPath("$.history[0].afterValue").value(1500))
			.andExpect(jsonPath("$.history[0].reason").value("종이로 받음"));
	}

	@Test
	@DisplayName("있는 값을 고치려면 사유가 꼭 있어야 하고, 고치면 확인 필요가 풀리며 입주민은 더 고칠 수 없다")
	void edit() throws Exception {
		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		admin.put(reading(u101, thisMonth), "{\"value\": 1009, \"reason\": \" \"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("REASON_REQUIRED"));

		admin.put(reading(u101, thisMonth), "{\"value\": 1009, \"reason\": \"자리를 잘못 적음 (0990 → 1009)\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.months[0].value").value(1009))
			.andExpect(jsonPath("$.months[0].usage").value(9))
			.andExpect(jsonPath("$.months[0].writtenBy").value("OFFICE_EDITED"))
			.andExpect(jsonPath("$.months[0].reviewStatus").value("NONE"))
			.andExpect(jsonPath("$.history[0].action").value("READING_UPDATE"))
			.andExpect(jsonPath("$.history[0].beforeValue").value(990))
			.andExpect(jsonPath("$.history[0].afterValue").value(1009));

		// 처음 적은 사람은 그대로 입주민이다
		assertThat(jdbc.sql("""
				SELECT a.login_id FROM meter_reading r JOIN account a ON a.id = r.created_by
				 WHERE r.unit_id = :u AND r.value = 1009
				""").param("u", u101).query(String.class).single()).isEqualTo("ga101");

		// 관리사무소가 고친 값은 입주민이 바꾸지 않는다 (D-031)
		ApiClient.login(mvc, "ga101", TestData.PASSWORD)
			.put("/api/resident/reading", "{\"value\": 1010}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ENTERED_BY_OFFICE"));
	}

	@Test
	@DisplayName("지난달도 고칠 수 있고, 자릿수 밖 값은 400")
	void pastMonthAndInvalid() throws Exception {
		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		admin.put(reading(u101, thisMonth.minusMonths(1)), "{\"value\": 980, \"reason\": \"계량기 다시 확인\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.months[1].value").value(980))
			.andExpect(jsonPath("$.months[0].usage").value(10));
		admin.put(reading(u102, thisMonth), "{\"value\": 10000}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_VALUE"));
	}

	@Test
	@DisplayName("확인 필요를 확인 완료로 바꾸면 이력에 남고, 두 번째는 409")
	void resolve() throws Exception {
		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		admin.post(reading(u101, thisMonth) + "/review", null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.months[0].reviewStatus").value("RESOLVED"))
			.andExpect(jsonPath("$.months[0].reviewReason").value("DECREASED"))
			.andExpect(jsonPath("$.history[0].action").value("READING_REVIEW"));
		admin.post(reading(u101, thisMonth) + "/review", null)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("NOTHING_TO_REVIEW"));
	}

	@Test
	@DisplayName("없는 세대·회차는 404, 관리자만 부를 수 있다")
	void notFoundAndAccess() throws Exception {
		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		admin.get(path(999_999)).andExpect(status().isNotFound());
		admin.put(reading(u101, YearMonth.of(2001, 1)), "{\"value\": 1}").andExpect(status().isNotFound());
		ApiClient.login(mvc, "guard1", TestData.PASSWORD).get(path(u101)).andExpect(status().isForbidden());
	}
}

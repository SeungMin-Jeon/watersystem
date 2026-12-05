package com.ukil.watersystem.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ukil.watersystem.TestcontainersConfiguration;
import com.ukil.watersystem.config.TimeConfig;
import com.ukil.watersystem.support.ApiClient;
import com.ukil.watersystem.support.TestData;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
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

/** 입주민 검침값 입력 API (P3, D-012·D-031). 가짜 데이터만 쓴다 (가동 501호, 지난달 1200). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ResidentReadingApiTests {

	private static final String PATH = "/api/resident/reading";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	TestData data;

	long unitId;

	long thisPeriod;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc, passwordEncoder);
		unitId = data.resident("ga501", "가", "501");
		Instant now = Instant.now();
		LocalDate thisMonth = YearMonth.now(TimeConfig.ZONE).atDay(1);
		long lastPeriod = data.period(thisMonth.minusMonths(1), now.minus(Duration.ofDays(35)),
				now.minus(Duration.ofDays(25)));
		data.reading(unitId, lastPeriod, 1200, "RESIDENT", data.accountId("ga501"));
		// 이번 달: 나흘 전에 열렸고 닷새 뒤가 기한
		thisPeriod = data.period(thisMonth, now.minus(Duration.ofDays(4)), now.plus(Duration.ofDays(5)));
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	@Test
	@DisplayName("아직 안 냈으면 이번 달 기간, 지난달 값을 보여 주고 적을 수 있다")
	void viewBeforeSubmit() throws Exception {
		resident().get(PATH)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.buildingName").value("가"))
			.andExpect(jsonPath("$.unitNo").value("501"))
			.andExpect(jsonPath("$.meterDigits").value(4))
			.andExpect(jsonPath("$.period.phase").value("OPEN"))
			.andExpect(jsonPath("$.reading").isEmpty())
			.andExpect(jsonPath("$.previous.value").value(1200))
			.andExpect(jsonPath("$.canWrite").value(true));
	}

	@Test
	@DisplayName("값을 내면 저장되고 변경 이력이 남는다. 다시 내면 고쳐지고 처음 낸 시각은 그대로다")
	void submitAndEdit() throws Exception {
		ApiClient client = resident();
		client.put(PATH, "{\"value\": 1234}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.reading.value").value(1234))
			.andExpect(jsonPath("$.reading.writtenBy").value("RESIDENT"))
			.andExpect(jsonPath("$.reading.needsReview").value(false));
		Instant firstSubmitted = submittedAt();

		client.put(PATH, "{\"value\": 1250}").andExpect(status().isOk()).andExpect(jsonPath("$.reading.value").value(1250));

		assertThat(count("SELECT count(*) FROM meter_reading WHERE period_id = " + thisPeriod)).isEqualTo(1);
		assertThat(submittedAt()).isEqualTo(firstSubmitted);
		assertThat(jdbc.sql("SELECT action FROM audit_log ORDER BY id").query(String.class).list())
			.containsExactly("READING_CREATE", "READING_UPDATE");
		assertThat(jdbc.sql("SELECT (before_value->>'value')::int FROM audit_log WHERE action = 'READING_UPDATE'")
			.query(Integer.class)
			.single()).isEqualTo(1234);

		// 같은 값을 다시 내면 아무것도 바뀌지 않는다
		client.put(PATH, "{\"value\": 1250}").andExpect(status().isOk());
		assertThat(count("SELECT count(*) FROM audit_log")).isEqualTo(2);
	}

	@Test
	@DisplayName("지난달보다 작아도 받되 확인 필요로 표시한다 (D-012)")
	void decreasedIsAcceptedButFlagged() throws Exception {
		resident().put(PATH, "{\"value\": 1100}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.reading.needsReview").value(true));
		assertThat(jdbc.sql("SELECT review_status || '/' || review_reason FROM meter_reading WHERE period_id = ?")
			.param(thisPeriod)
			.query(String.class)
			.single()).isEqualTo("NEEDS_REVIEW/DECREASED");
	}

	@Test
	@DisplayName("계량기에 적힐 수 없는 값(다섯 자리, 음수, 소수)은 거절한다")
	void invalidValues() throws Exception {
		ApiClient client = resident();
		for (String value : new String[] { "10000", "-1", "12.5" }) {
			client.put(PATH, "{\"value\": " + value + "}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VALUE"));
		}
		assertThat(count("SELECT count(*) FROM meter_reading WHERE period_id = " + thisPeriod)).isZero();
	}

	@Test
	@DisplayName("기한이 지나면 적거나 고칠 수 없다")
	void closedPeriod() throws Exception {
		jdbc.sql("UPDATE reading_period SET deadline_at = now() - interval '1 hour', opens_at = now() - interval '9 days' WHERE id = ?")
			.param(thisPeriod)
			.update();
		ApiClient client = resident();
		client.get(PATH).andExpect(jsonPath("$.period.phase").value("CLOSED")).andExpect(jsonPath("$.canWrite").value(false));
		client.put(PATH, "{\"value\": 1234}").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_OPEN"));
	}

	@Test
	@DisplayName("관리사무소가 대신 적은 값은 입주민이 바꿀 수 없다 (D-031)")
	void officeValueIsKept() throws Exception {
		long adminId = data.staff("admin1", "ADMIN");
		data.reading(unitId, thisPeriod, 1230, "ADMIN_PROXY", adminId);
		ApiClient client = resident();
		client.get(PATH)
			.andExpect(jsonPath("$.reading.writtenBy").value("OFFICE_PROXY"))
			.andExpect(jsonPath("$.canWrite").value(false));
		client.put(PATH, "{\"value\": 1234}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ENTERED_BY_OFFICE"));
	}

	@Test
	@DisplayName("경비원·관리자는 입주민 API 를 쓸 수 없다")
	void staffCannotUseResidentApi() throws Exception {
		data.staff("guard1", "GUARD");
		ApiClient.login(mvc, "guard1", TestData.PASSWORD).get(PATH).andExpect(status().isForbidden());
	}

	private ApiClient resident() throws Exception {
		return ApiClient.login(mvc, "ga501", TestData.PASSWORD);
	}

	private Instant submittedAt() {
		return jdbc.sql("SELECT submitted_at FROM meter_reading WHERE period_id = ?")
			.param(thisPeriod)
			.query(java.time.OffsetDateTime.class)
			.single()
			.toInstant();
	}

	private long count(String sql) {
		return jdbc.sql(sql).query(Long.class).single();
	}
}

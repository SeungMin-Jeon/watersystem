package com.ukil.watersystem.reading;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ukil.watersystem.TestcontainersConfiguration;
import com.ukil.watersystem.support.ApiClient;
import com.ukil.watersystem.support.TestData;
import java.time.LocalDate;
import java.time.ZoneOffset;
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
 * 입주민 한 해 기록 API (P4). 지난 해(2024~2025)의 가짜 기록으로 시험해 오늘 날짜와 상관없이 같은 결과가 나온다.
 * 2024-12 기준값 1000 → 2025-01 1020 → 2025-02 없음 → 2025-03 1050 → 2025-04 자동 부과 1080 → 2025-05 1070(작아짐)
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ResidentHistoryApiTests {

	private static final String PATH = "/api/resident/reading/history";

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
		long unitId = data.resident("ga501", "가", "501");
		long residentId = data.accountId("ga501");
		long adminId = data.staff("admin1", "ADMIN");
		data.reading(unitId, period(2024, 12), 1000, "BASELINE", adminId);
		data.reading(unitId, period(2025, 1), 1020, "RESIDENT", residentId);
		period(2025, 2);
		data.reading(unitId, period(2025, 3), 1050, "RESIDENT", residentId);
		data.reading(unitId, period(2025, 4), 1080, "PENALTY", null);
		long may = data.reading(unitId, period(2025, 5), 1070, "RESIDENT", residentId);
		jdbc.sql("UPDATE meter_reading SET review_status = 'NEEDS_REVIEW', review_reason = 'DECREASED' WHERE id = ?")
			.param(may)
			.update();
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	@Test
	@DisplayName("달마다 값, 쓴 양(직전 기록과의 차이), 누가 적었는지를 보여 준다. 빈 달은 건너뛰고 그 앞 기록과 비교한다")
	void yearHistory() throws Exception {
		resident().get(PATH + "?year=2025")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.year").value(2025))
			.andExpect(jsonPath("$.firstYear").value(2024))
			.andExpect(jsonPath("$.months.length()").value(5))
			// 1월: 작년 12월 기준값 1000 과 비교 (해가 바뀌어도 이어진다)
			.andExpect(jsonPath("$.months[0].yearMonth").value("2025-01"))
			.andExpect(jsonPath("$.months[0].usage").value(20))
			.andExpect(jsonPath("$.months[0].writtenBy").value("RESIDENT"))
			// 2월: 기록 없음
			.andExpect(jsonPath("$.months[1].value").isEmpty())
			// 3월: 빈 2월을 건너뛰고 1월 1020 과 비교
			.andExpect(jsonPath("$.months[2].usage").value(30))
			.andExpect(jsonPath("$.months[3].writtenBy").value("AUTO"))
			// 5월: 줄었으면 쓴 양을 계산하지 않고 확인 필요를 알린다
			.andExpect(jsonPath("$.months[4].usage").isEmpty())
			.andExpect(jsonPath("$.months[4].needsReview").value(true));
	}

	@Test
	@DisplayName("작년 보기: 관리사무소가 넣은 기준값은 '처음 등록한 숫자'로, 기록이 없는 해는 가장 이른 해로 맞춘다")
	void earlierYears() throws Exception {
		ApiClient client = resident();
		client.get(PATH + "?year=2024")
			.andExpect(jsonPath("$.months.length()").value(1))
			.andExpect(jsonPath("$.months[0].writtenBy").value("BASELINE"))
			.andExpect(jsonPath("$.months[0].usage").isEmpty());
		client.get(PATH + "?year=1990").andExpect(jsonPath("$.year").value(2024));
	}

	@Test
	@DisplayName("회차가 하나도 없는 운영 첫날에도 오류 없이 빈 올해 기록을 보여 준다 (테스트 단계에서 찾은 문제)")
	void noPeriodsYet() throws Exception {
		jdbc.sql("DELETE FROM meter_reading").update();
		jdbc.sql("DELETE FROM reading_period").update();
		int thisYear = java.time.Year.now(com.ukil.watersystem.config.TimeConfig.ZONE).getValue();
		resident().get(PATH)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.year").value(thisYear))
			.andExpect(jsonPath("$.firstYear").value(thisYear))
			.andExpect(jsonPath("$.months.length()").value(0));
	}

	private long period(int year, int month) {
		LocalDate ym = LocalDate.of(year, month, 1);
		return data.period(ym, ym.atStartOfDay().toInstant(ZoneOffset.UTC),
				ym.plusDays(9).atStartOfDay().toInstant(ZoneOffset.UTC));
	}

	private ApiClient resident() throws Exception {
		return ApiClient.login(mvc, "ga501", TestData.PASSWORD);
	}
}

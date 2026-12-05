package com.ukil.watersystem.setting;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ukil.watersystem.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/** 로그인 전 공개 API (D-025). 가짜 데이터만 쓴다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class PublicApartmentApiTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@AfterEach
	void cleanUp() {
		jdbc.sql("DELETE FROM account").update();
		jdbc.sql("DELETE FROM unit").update();
	}

	@Test
	@DisplayName("로그인하지 않아도 아파트 이름과, 입주민 계정이 있는 동을 가나다 순으로 아이디 앞부분과 함께 받는다")
	void apartmentAndBuildings() throws Exception {
		// 일부러 나동을 먼저 넣는다. 응답은 가나다 순이어야 한다.
		resident("나", "201", "na201");
		resident("가", "501", "ga501");
		resident("가", "502", "ga502");
		// 계정이 없는 세대만 있는 동은 로그인할 수 없으므로 목록에 없다
		jdbc.sql("INSERT INTO unit (building_name, unit_no) VALUES ('다', '101')").update();
		// 경비원 계정은 동 목록과 상관없다
		jdbc.sql("INSERT INTO account (login_id, password_hash, role) VALUES ('guard1', 'x', 'GUARD')").update();

		mvc.perform(get("/api/public/apartment"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.apartmentName").value("욱일아파트"))
			.andExpect(jsonPath("$.buildings.length()").value(2))
			.andExpect(jsonPath("$.buildings[0].name").value("가"))
			.andExpect(jsonPath("$.buildings[0].loginIdPrefix").value("ga"))
			.andExpect(jsonPath("$.buildings[1].name").value("나"))
			.andExpect(jsonPath("$.buildings[1].loginIdPrefix").value("na"))
			// 비밀번호 변경 화면이 "6자 이상"을 미리 보여 줄 수 있게 설정 값을 그대로 준다
			.andExpect(jsonPath("$.passwordMinLength").value(6));
	}

	@Test
	@DisplayName("한 동에서 아이디 앞부분이 섞여 있으면 가장 많이 쓰인 것을 준다")
	void mostCommonPrefix() throws Exception {
		resident("가", "501", "ga501");
		resident("가", "502", "ga502");
		resident("가", "503", "ka503");

		mvc.perform(get("/api/public/apartment"))
			.andExpect(jsonPath("$.buildings.length()").value(1))
			.andExpect(jsonPath("$.buildings[0].loginIdPrefix").value("ga"));
	}

	private void resident(String building, String unitNo, String loginId) {
		Long unitId = jdbc.sql("INSERT INTO unit (building_name, unit_no) VALUES (?, ?) RETURNING id")
			.params(building, unitNo)
			.query(Long.class)
			.single();
		jdbc.sql("INSERT INTO account (login_id, password_hash, role, unit_id) VALUES (?, 'x', 'RESIDENT', ?)")
			.params(loginId, unitId)
			.update();
	}
}

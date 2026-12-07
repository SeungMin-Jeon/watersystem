package com.ukil.watersystem.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.ukil.watersystem.TestcontainersConfiguration;
import com.ukil.watersystem.support.ApiClient;
import com.ukil.watersystem.support.TestData;
import java.util.LinkedHashMap;
import java.util.Map;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 역할별 권한 표 (D-003, D-037). 모든 API 를 로그인 안 한 사람·입주민·경비원·관리자로 불러 본다.
 *
 * 결과 칸: 허용 = 막히지 않음(401·403 이 아님), 401 = 로그인 필요, 403 = 역할 때문에 막힘.
 * "허용"인 칸도 데이터를 바꾸지 않도록 없는 번호(0)나 빈 본문({})으로 부른다. 그래서 404·400 이 나와도 허용이다.
 * 새 API 를 만들면 이 표에 한 줄을 더한다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RoleAccessTests {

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
		data.resident("ga101", "가", "101");
		data.staff("guard1", "GUARD");
		data.staff("admin1", "ADMIN");
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	@ParameterizedTest(name = "{0} {1}")
	@CsvSource(delimiter = '|', quoteCharacter = '\'', textBlock = """
			# 방법 | 주소                                          | 본문 | 로그인 안 함 | 입주민 | 경비원 | 관리자
			GET    | /api/public/apartment                         |      | 허용 | 허용 | 허용 | 허용
			GET    | /api/auth/me                                  |      | 401  | 허용 | 허용 | 허용
			POST   | /api/auth/password                            | {}   | 401  | 허용 | 허용 | 허용
			GET    | /api/resident/reading                         |      | 401  | 허용 | 403  | 403
			PUT    | /api/resident/reading                         | {}   | 401  | 허용 | 403  | 403
			GET    | /api/resident/reading/history                 |      | 401  | 허용 | 403  | 403
			GET    | /api/guard/status                             |      | 401  | 403  | 허용 | 허용
			GET    | /api/admin/status                             |      | 401  | 403  | 403  | 허용
			GET    | /api/admin/units/0                            |      | 401  | 403  | 403  | 허용
			PUT    | /api/admin/units/0/readings/2026-01           | {}   | 401  | 403  | 403  | 허용
			POST   | /api/admin/units/0/readings/2026-01/review    |      | 401  | 403  | 403  | 허용
			GET    | /api/admin/accounts                           |      | 401  | 403  | 403  | 허용
			POST   | /api/admin/accounts/0/password-reset          |      | 401  | 403  | 403  | 허용
			POST   | /api/admin/accounts/0/unlock                  |      | 401  | 403  | 403  | 허용
			GET    | /api/없는-주소                                 |      | 401  | 허용 | 허용 | 허용
			""")
	@DisplayName("역할별 권한 표")
	void roleTable(String method, String path, String body, String anonymous, String resident, String guard,
			String admin) throws Exception {
		Map<String, ApiClient> clients = new LinkedHashMap<>();
		clients.put("로그인 안 함", ApiClient.anonymous(mvc));
		clients.put("입주민", ApiClient.login(mvc, "ga101", TestData.PASSWORD));
		clients.put("경비원", ApiClient.login(mvc, "guard1", TestData.PASSWORD));
		clients.put("관리자", ApiClient.login(mvc, "admin1", TestData.PASSWORD));
		String[] expected = { anonymous, resident, guard, admin };

		// 네 칸을 모두 확인한 뒤 틀린 칸을 한꺼번에 알려 준다
		SoftAssertions softly = new SoftAssertions();
		int i = 0;
		for (Map.Entry<String, ApiClient> who : clients.entrySet()) {
			int status = who.getValue().call(method, path, body).andReturn().getResponse().getStatus();
			String want = expected[i++];
			String label = "%s %s 을(를) %s 이(가) 부르면".formatted(method, path, who.getKey());
			if (want.equals("허용")) {
				softly.assertThat(status).as(label + " 막히지 않아야 한다").isNotIn(401, 403);
			}
			else {
				softly.assertThat(status).as(label).isEqualTo(Integer.parseInt(want));
			}
		}
		softly.assertAll();
	}

	@Test
	@DisplayName("로그인했어도 CSRF 값 없이 바꾸는 요청을 보내면 403 (다른 사이트가 몰래 보내는 요청을 막는다)")
	void changeWithoutCsrfIsBlocked() throws Exception {
		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		int status = admin.callWithoutCsrf("POST", "/api/admin/accounts/0/unlock").andReturn().getResponse().getStatus();
		assertThat(status).isEqualTo(403);
	}
}

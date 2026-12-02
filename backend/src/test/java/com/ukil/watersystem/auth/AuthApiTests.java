package com.ukil.watersystem.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ukil.watersystem.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 로그인 API 통합 테스트. Testcontainers 로 실제 PostgreSQL 을 띄우고, 화면이 하는 순서 그대로 요청한다.
 * 계정은 가짜 데이터만 쓴다 (가동 501호, 비밀번호 test-pass-1234).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTests {

	private static final String LOGIN_ID = "ga501";
	private static final String PASSWORD = "test-pass-1234";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	@BeforeEach
	void createFakeAccount() {
		Long unitId = jdbc.sql("INSERT INTO unit (building_name, unit_no) VALUES ('가', '501') RETURNING id")
			.query(Long.class)
			.single();
		jdbc.sql("INSERT INTO account (login_id, password_hash, role, unit_id) VALUES (?, ?, 'RESIDENT', ?)")
			.params(LOGIN_ID, passwordEncoder.encode(PASSWORD), unitId)
			.update();
	}

	@AfterEach
	void cleanUp() {
		jdbc.sql("DELETE FROM spring_session").update();
		jdbc.sql("DELETE FROM account").update();
		jdbc.sql("DELETE FROM unit").update();
		jdbc.sql("UPDATE apartment_setting SET login_keep_days = NULL").update();
	}

	@Test
	@DisplayName("맞는 비밀번호로 로그인하면 세션 쿠키를 받고, 그 쿠키로 내 정보를 볼 수 있다")
	void loginSuccess() throws Exception {
		MvcResult login = login(LOGIN_ID, PASSWORD).andExpect(status().isOk())
			.andExpect(jsonPath("$.loginId").value(LOGIN_ID))
			.andExpect(jsonPath("$.role").value("RESIDENT"))
			.andExpect(jsonPath("$.buildingName").value("가"))
			.andExpect(jsonPath("$.unitNo").value("501"))
			.andExpect(jsonPath("$.mustChangePassword").value(false))
			.andReturn();

		// 쿠키 속성(HttpOnly, SameSite)은 실제 서버에서만 붙으므로 SessionCookieTests 에서 확인한다.
		Cookie session = lastCookie(login, "SESSION");
		assertThat(session).isNotNull();

		mvc.perform(get("/api/auth/me").cookie(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.loginId").value(LOGIN_ID));

		// 세션이 DB 에 아이디와 함께 저장됐다 (D-018)
		assertThat(jdbc.sql("SELECT principal_name FROM spring_session").query(String.class).list())
			.containsExactly(LOGIN_ID);
		assertThat(jdbc.sql("SELECT last_login_at IS NOT NULL FROM account").query(Boolean.class).single()).isTrue();
	}

	@Test
	@DisplayName("비밀번호가 틀리면 401 BAD_CREDENTIALS 이고 틀린 횟수가 1 늘어난다")
	void wrongPassword() throws Exception {
		login(LOGIN_ID, "wrong").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));

		assertThat(failedCount()).isEqualTo(1);
	}

	@Test
	@DisplayName("없는 아이디도 비밀번호 틀림과 같은 답을 받는다 (아이디가 있는지 알려 주지 않는다)")
	void unknownLoginId() throws Exception {
		login("ba999", PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
	}

	@Test
	@DisplayName("10회 틀리면 잠기고, 잠긴 동안은 맞는 비밀번호도 LOCKED 이다 (D-020)")
	void lockAfterTenFailures() throws Exception {
		for (int i = 0; i < 9; i++) {
			login(LOGIN_ID, "wrong").andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
		}
		assertThat(failedCount()).isEqualTo(9);

		login(LOGIN_ID, "wrong").andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
		assertThat(failedCount()).isZero();
		assertThat(jdbc.sql("SELECT locked_until > now() + interval '4 minutes' FROM account")
			.query(Boolean.class)
			.single()).isTrue();

		login(LOGIN_ID, PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("LOCKED"))
			.andExpect(jsonPath("$.lockMinutes").value(5));
	}

	@Test
	@DisplayName("잠금 시간이 지나면 다시 로그인할 수 있다")
	void unlockAfterLockTime() throws Exception {
		jdbc.sql("UPDATE account SET locked_until = now() - interval '1 second'").update();

		login(LOGIN_ID, PASSWORD).andExpect(status().isOk());
		assertThat(jdbc.sql("SELECT locked_until IS NULL FROM account").query(Boolean.class).single()).isTrue();
	}

	@Test
	@DisplayName("로그인에 성공하면 그동안 틀린 횟수가 0이 된다")
	void successResetsFailedCount() throws Exception {
		login(LOGIN_ID, "wrong");
		login(LOGIN_ID, "wrong");
		login(LOGIN_ID, PASSWORD).andExpect(status().isOk());

		assertThat(failedCount()).isZero();
	}

	@Test
	@DisplayName("정지된 계정은 401 DISABLED")
	void disabledAccount() throws Exception {
		jdbc.sql("UPDATE account SET enabled = FALSE").update();

		login(LOGIN_ID, PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("DISABLED"));
	}

	@Test
	@DisplayName("로그인하지 않고 내 정보를 보면 401")
	void meWithoutLogin() throws Exception {
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("CSRF 토큰 없이 로그인하면 403")
	void loginWithoutCsrf() throws Exception {
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(loginJson(LOGIN_ID, PASSWORD)))
			.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("로그아웃하면 세션이 DB 에서 지워지고 같은 쿠키로는 내 정보를 볼 수 없다")
	void logout() throws Exception {
		MvcResult login = login(LOGIN_ID, PASSWORD).andExpect(status().isOk()).andReturn();
		Cookie session = lastCookie(login, "SESSION");
		// 로그인하면서 CSRF 토큰이 새로 바뀌어 응답 쿠키로 왔다 (옛 값 지우기 → 새 값 순서라 마지막 것이 새 값)
		Cookie csrf = lastCookie(login, "XSRF-TOKEN");
		assertThat(csrf).isNotNull();
		assertThat(csrf.getValue()).isNotEmpty();

		mvc.perform(post("/api/auth/logout").cookie(session, csrf).header("X-XSRF-TOKEN", csrf.getValue()))
			.andExpect(status().isNoContent());

		assertThat(jdbc.sql("SELECT count(*) FROM spring_session").query(Long.class).single()).isZero();
		mvc.perform(get("/api/auth/me").cookie(session)).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("설정의 로그인 유지 기간(login_keep_days)이 세션 유지 시간이 된다")
	void loginKeepDays() throws Exception {
		jdbc.sql("UPDATE apartment_setting SET login_keep_days = 90").update();

		login(LOGIN_ID, PASSWORD).andExpect(status().isOk());

		assertThat(jdbc.sql("SELECT max_inactive_interval FROM spring_session").query(Integer.class).single())
			.isEqualTo(90 * 24 * 60 * 60);
	}

	@Test
	@DisplayName("로그인 유지 기간을 정하지 않았으면 서버 기본값(30분)을 쓴다")
	void loginKeepDaysNotSet() throws Exception {
		login(LOGIN_ID, PASSWORD).andExpect(status().isOk());

		assertThat(jdbc.sql("SELECT max_inactive_interval FROM spring_session").query(Integer.class).single())
			.isEqualTo(30 * 60);
	}

	@Test
	@DisplayName("비밀번호를 바꾸면 새 비밀번호로만 로그인할 수 있다")
	void changePassword() throws Exception {
		MvcResult login = login(LOGIN_ID, PASSWORD).andExpect(status().isOk()).andReturn();

		changePassword(login, PASSWORD, "river7392").andExpect(status().isNoContent());

		login(LOGIN_ID, PASSWORD).andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
		login(LOGIN_ID, "river7392").andExpect(status().isOk());
	}

	@Test
	@DisplayName("현재 비밀번호가 틀리면 바꾸지 않는다")
	void changePasswordWrongCurrent() throws Exception {
		MvcResult login = login(LOGIN_ID, PASSWORD).andExpect(status().isOk()).andReturn();

		changePassword(login, "wrong", "river7392").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_MISMATCH"));
		login(LOGIN_ID, PASSWORD).andExpect(status().isOk());
	}

	@Test
	@DisplayName("규칙에 어긋나거나 현재와 같은 비밀번호는 거절한다 (D-021)")
	void changePasswordRejectedByPolicy() throws Exception {
		MvcResult login = login(LOGIN_ID, PASSWORD).andExpect(status().isOk()).andReturn();

		changePassword(login, PASSWORD, "12345").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("TOO_SHORT"))
			.andExpect(jsonPath("$.minLength").value(6));
		changePassword(login, PASSWORD, "123456").andExpect(jsonPath("$.code").value("SEQUENTIAL_CHARACTERS"));
		changePassword(login, PASSWORD, "501501").andExpect(jsonPath("$.code").value("CONTAINS_ACCOUNT_INFO"));
		changePassword(login, PASSWORD, PASSWORD).andExpect(jsonPath("$.code").value("SAME_AS_CURRENT"));
	}

	@Test
	@DisplayName("비밀번호를 바꾸면 다른 기기의 로그인은 끊기고 지금 기기는 유지된다")
	void changePasswordLogsOutOtherDevices() throws Exception {
		MvcResult phone = login(LOGIN_ID, PASSWORD).andExpect(status().isOk()).andReturn();
		MvcResult tablet = login(LOGIN_ID, PASSWORD).andExpect(status().isOk()).andReturn();
		assertThat(jdbc.sql("SELECT count(*) FROM spring_session").query(Long.class).single()).isEqualTo(2);

		changePassword(phone, PASSWORD, "river7392").andExpect(status().isNoContent());

		mvc.perform(get("/api/auth/me").cookie(lastCookie(phone, "SESSION"))).andExpect(status().isOk());
		mvc.perform(get("/api/auth/me").cookie(lastCookie(tablet, "SESSION"))).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("비밀번호 변경이 필요한 계정은 바꾸기 전까지 다른 기능을 쓸 수 없다")
	void mustChangePassword() throws Exception {
		jdbc.sql("UPDATE account SET must_change_password = TRUE").update();
		MvcResult login = login(LOGIN_ID, PASSWORD).andExpect(status().isOk())
			.andExpect(jsonPath("$.mustChangePassword").value(true))
			.andReturn();
		Cookie session = lastCookie(login, "SESSION");

		// 내 정보는 볼 수 있다
		mvc.perform(get("/api/auth/me").cookie(session)).andExpect(status().isOk());
		// 그 밖의 기능은 막힌다 (아직 다른 API 가 없어 임의의 주소로 확인한다)
		mvc.perform(get("/api/readings").cookie(session))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

		changePassword(login, PASSWORD, "river7392").andExpect(status().isNoContent());

		mvc.perform(get("/api/auth/me").cookie(session)).andExpect(jsonPath("$.mustChangePassword").value(false));
		// 이제 막히지 않는다 (없는 주소라 404)
		mvc.perform(get("/api/readings").cookie(session)).andExpect(status().isNotFound());
	}

	/** 로그인한 쿠키(세션, CSRF)로 비밀번호 변경을 요청한다. */
	private org.springframework.test.web.servlet.ResultActions changePassword(MvcResult login, String current,
			String next) throws Exception {
		Cookie csrf = lastCookie(login, "XSRF-TOKEN");
		return mvc.perform(post("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"currentPassword": "%s", "newPassword": "%s"}
					""".formatted(current, next))
			.cookie(lastCookie(login, "SESSION"), csrf)
			.header("X-XSRF-TOKEN", csrf.getValue()));
	}

	/** 화면이 하는 순서대로: CSRF 쿠키를 받고 → 그 값을 헤더에 담아 로그인한다. */
	private org.springframework.test.web.servlet.ResultActions login(String loginId, String password) throws Exception {
		Cookie csrf = mvc.perform(get("/api/auth/csrf"))
			.andExpect(status().isNoContent())
			.andReturn()
			.getResponse()
			.getCookie("XSRF-TOKEN");
		assertThat(csrf).isNotNull();
		MockHttpServletRequestBuilder request = post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content(loginJson(loginId, password))
			.cookie(csrf)
			.header("X-XSRF-TOKEN", csrf.getValue());
		return mvc.perform(request);
	}

	/** 같은 이름의 쿠키가 여러 번 오면 브라우저는 마지막 것을 쓴다. */
	private static Cookie lastCookie(MvcResult result, String name) {
		Cookie found = null;
		for (Cookie cookie : result.getResponse().getCookies()) {
			if (cookie.getName().equals(name)) {
				found = cookie;
			}
		}
		return found;
	}

	private static String loginJson(String loginId, String password) {
		return """
				{"loginId": "%s", "password": "%s"}
				""".formatted(loginId, password);
	}

	private int failedCount() {
		return jdbc.sql("SELECT failed_login_count FROM account").query(Integer.class).single();
	}
}

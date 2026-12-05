package com.ukil.watersystem.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ukil.watersystem.TestcontainersConfiguration;
import com.ukil.watersystem.support.ApiClient;
import com.ukil.watersystem.support.TestData;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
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

/** 관리자 계정 관리 API (P8). ga501 은 잠겨 있다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AccountAdminApiTests {

	private static final String PATH = "/api/admin/accounts";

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
		data.resident("ga501", "가", "501");
		data.resident("ga101", "가", "101");
		data.staff("guard1", "GUARD");
		data.staff("admin1", "ADMIN");
	}

	@AfterEach
	void cleanUp() {
		data.cleanUp();
	}

	private void lock(String loginId) {
		jdbc.sql("UPDATE account SET failed_login_count = 10, locked_until = :until WHERE login_id = :id")
			.param("until", OffsetDateTime.ofInstant(Instant.now().plus(Duration.ofMinutes(5)), ZoneOffset.UTC))
			.param("id", loginId)
			.update();
	}

	private long id(String loginId) {
		return data.accountId(loginId);
	}

	@Test
	@DisplayName("모든 계정을 직원 먼저, 그다음 동·호수 순서로 보고, 잠긴 계정이 표시된다")
	void list() throws Exception {
		lock("ga501");
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.get(PATH)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(4))
			.andExpect(jsonPath("$[0].role").isNotEmpty())
			.andExpect(jsonPath("$[2].loginId").value("ga101"))
			.andExpect(jsonPath("$[2].locked").value(false))
			.andExpect(jsonPath("$[3].loginId").value("ga501"))
			.andExpect(jsonPath("$[3].building").value("가"))
			.andExpect(jsonPath("$[3].unitNo").value("501"))
			.andExpect(jsonPath("$[3].locked").value(true))
			.andExpect(jsonPath("$[3].failedLoginCount").value(10))
			// 비밀번호 해시는 내보내지 않는다
			.andExpect(jsonPath("$[3].passwordHash").doesNotExist());
	}

	@Test
	@DisplayName("비밀번호 새로 만들기: 임시 비밀번호로 로그인되고, 바꾸기 전에는 다른 기능을 못 쓰며, 잠금·다른 기기 로그인이 풀린다")
	void resetPassword() throws Exception {
		lock("ga501");
		// 잠긴 ga501 은 로그인해 있을 수 없으니, 다른 기기 끊김은 ga101 로 본다
		ApiClient otherDevice = ApiClient.login(mvc, "ga101", TestData.PASSWORD);
		otherDevice.get("/api/auth/me").andExpect(status().isOk());

		ApiClient admin = ApiClient.login(mvc, "admin1", TestData.PASSWORD);
		String body = admin.post(PATH + "/" + id("ga501") + "/password-reset", null)
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.loginId").value("ga501"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		String temporary = body.replaceAll(".*\"temporaryPassword\":\"(\\d+)\".*", "$1");
		assertThat(temporary).matches("\\d{8}");

		// 잠금이 풀리고 임시 비밀번호로 들어간다. 옛 비밀번호는 안 된다
		ApiClient resident = ApiClient.login(mvc, "ga501", temporary);
		resident.get("/api/auth/me")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.mustChangePassword").value(true));
		resident.get("/api/resident/reading").andExpect(status().isForbidden());
		String hash = jdbc.sql("SELECT password_hash FROM account WHERE login_id = 'ga501'").query(String.class).single();
		assertThat(passwordEncoder.matches(TestData.PASSWORD, hash)).isFalse();

		// 다른 계정(ga101)도 새로 만들면 로그인해 있던 기기가 끊긴다
		admin.post(PATH + "/" + id("ga101") + "/password-reset", null).andExpect(status().isOk());
		otherDevice.get("/api/auth/me").andExpect(status().isUnauthorized());

		// 변경 이력에는 남지만 비밀번호 값은 남지 않는다
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'PASSWORD_RESET'").query(Long.class).single())
			.isEqualTo(2);
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE after_value::text LIKE :p")
			.param("p", "%" + temporary + "%")
			.query(Long.class)
			.single()).isZero();
	}

	@Test
	@DisplayName("자기 계정의 비밀번호는 여기서 새로 만들지 않는다 (409)")
	void notSelf() throws Exception {
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.post(PATH + "/" + id("admin1") + "/password-reset", null)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("SELF"));
	}

	@Test
	@DisplayName("잠금 풀기: 바로 다시 로그인할 수 있고 비밀번호는 그대로다")
	void unlock() throws Exception {
		lock("ga501");
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.post(PATH + "/" + id("ga501") + "/unlock", null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.locked").value(false))
			.andExpect(jsonPath("$.failedLoginCount").value(0));
		ApiClient.login(mvc, "ga501", TestData.PASSWORD).get("/api/auth/me").andExpect(status().isOk());
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'ACCOUNT_UNLOCK'").query(Long.class).single())
			.isEqualTo(1);
	}

	@Test
	@DisplayName("관리자만 부를 수 있고, 없는 계정은 404")
	void accessAndNotFound() throws Exception {
		ApiClient.login(mvc, "guard1", TestData.PASSWORD).get(PATH).andExpect(status().isForbidden());
		ApiClient.login(mvc, "ga101", TestData.PASSWORD)
			.post(PATH + "/" + id("ga501") + "/unlock", null)
			.andExpect(status().isForbidden());
		ApiClient.login(mvc, "admin1", TestData.PASSWORD)
			.post(PATH + "/999999/unlock", null)
			.andExpect(status().isNotFound());
	}
}

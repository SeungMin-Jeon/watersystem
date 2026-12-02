package com.ukil.watersystem.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.ukil.watersystem.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 세션 쿠키의 보안 속성 확인 (D-018). 쿠키 속성은 실제 웹 서버가 떠 있을 때만 붙으므로, 빈 포트에 서버를 띄워 진짜 HTTP 로 요청한다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SessionCookieTests {

	@LocalServerPort
	int port;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	@AfterEach
	void cleanUp() {
		jdbc.sql("DELETE FROM spring_session").update();
		jdbc.sql("DELETE FROM account").update();
		jdbc.sql("DELETE FROM unit").update();
	}

	@Test
	@DisplayName("로그인 쿠키(SESSION)는 HttpOnly, SameSite=Lax 이고 개발 환경에서는 Secure 가 아니다")
	void sessionCookieAttributes() throws Exception {
		Long unitId = jdbc.sql("INSERT INTO unit (building_name, unit_no) VALUES ('나', '201') RETURNING id")
			.query(Long.class)
			.single();
		jdbc.sql("INSERT INTO account (login_id, password_hash, role, unit_id) VALUES ('na201', ?, 'RESIDENT', ?)")
			.params(passwordEncoder.encode("test-pass-1234"), unitId)
			.update();

		HttpClient client = HttpClient.newHttpClient();
		HttpResponse<Void> csrfResponse = client.send(HttpRequest.newBuilder(url("/api/auth/csrf")).GET().build(),
				HttpResponse.BodyHandlers.discarding());
		String csrf = cookieValue(csrfResponse.headers().allValues("Set-Cookie"), "XSRF-TOKEN");

		HttpResponse<String> login = client.send(HttpRequest.newBuilder(url("/api/auth/login"))
			.header("Content-Type", "application/json")
			.header("Cookie", "XSRF-TOKEN=" + csrf)
			.header("X-XSRF-TOKEN", csrf)
			.POST(HttpRequest.BodyPublishers.ofString("{\"loginId\":\"na201\",\"password\":\"test-pass-1234\"}"))
			.build(), HttpResponse.BodyHandlers.ofString());

		assertThat(login.statusCode()).isEqualTo(200);
		String sessionCookie = login.headers()
			.allValues("Set-Cookie")
			.stream()
			.filter(c -> c.startsWith("SESSION="))
			.findFirst()
			.orElseThrow();
		assertThat(sessionCookie).contains("HttpOnly").contains("SameSite=Lax").doesNotContain("Secure");
	}

	private URI url(String path) {
		return URI.create("http://localhost:" + port + path);
	}

	private static String cookieValue(List<String> setCookies, String name) {
		return setCookies.stream()
			.filter(c -> c.startsWith(name + "="))
			.map(c -> c.substring(name.length() + 1, c.indexOf(';')))
			.reduce((first, second) -> second)
			.orElseThrow();
	}
}

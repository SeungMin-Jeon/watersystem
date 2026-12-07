package com.ukil.watersystem.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * 테스트에서 화면처럼 API 를 부르는 도우미. 로그인하면 세션·CSRF 쿠키를 기억해 두고 요청마다 붙인다.
 */
public final class ApiClient {

	private final MockMvc mvc;
	private Cookie session;
	private Cookie csrf;

	private ApiClient(MockMvc mvc) {
		this.mvc = mvc;
	}

	/** 화면이 하는 순서대로: CSRF 쿠키를 받고 → 그 값을 헤더에 담아 로그인한다 */
	public static ApiClient login(MockMvc mvc, String loginId, String password) throws Exception {
		ApiClient client = new ApiClient(mvc);
		Cookie first = mvc.perform(MockMvcRequestBuilders.get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
		MvcResult result = mvc
			.perform(MockMvcRequestBuilders.post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"loginId": "%s", "password": "%s"}
						""".formatted(loginId, password))
				.cookie(first)
				.header("X-XSRF-TOKEN", first.getValue()))
			.andExpect(status().isOk())
			.andReturn();
		client.session = last(result, "SESSION");
		client.csrf = last(result, "XSRF-TOKEN");
		assertThat(client.session).isNotNull();
		return client;
	}

	/** 로그인하지 않은 사람: CSRF 쿠키만 받아 둔다 (CSRF 때문이 아니라 로그인이 없어서 막히는지 보려고) */
	public static ApiClient anonymous(MockMvc mvc) throws Exception {
		ApiClient client = new ApiClient(mvc);
		client.csrf = mvc.perform(MockMvcRequestBuilders.get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
		return client;
	}

	/** 방법(GET·PUT·POST)을 글자로 받아 부른다. 권한 표 테스트용 */
	public ResultActions call(String method, String path, String json) throws Exception {
		return switch (method) {
			case "GET" -> get(path);
			case "PUT" -> put(path, json);
			case "POST" -> post(path, json);
			default -> throw new IllegalArgumentException(method);
		};
	}

	/** 세션 쿠키만 붙이고 CSRF 값은 빼고 보낸다. CSRF 막기 확인용 */
	public ResultActions callWithoutCsrf(String method, String path) throws Exception {
		return mvc.perform(MockMvcRequestBuilders.request(org.springframework.http.HttpMethod.valueOf(method), path).cookie(session));
	}

	public ResultActions get(String path) throws Exception {
		return mvc.perform(with(MockMvcRequestBuilders.get(path)));
	}

	public ResultActions put(String path, String json) throws Exception {
		return mvc.perform(with(MockMvcRequestBuilders.put(path).contentType(MediaType.APPLICATION_JSON).content(json)));
	}

	public ResultActions post(String path, String json) throws Exception {
		MockHttpServletRequestBuilder request = MockMvcRequestBuilders.post(path);
		if (json != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(json);
		}
		return mvc.perform(with(request));
	}

	private MockHttpServletRequestBuilder with(MockHttpServletRequestBuilder request) {
		if (session != null) {
			request.cookie(session);
		}
		return request.cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue());
	}

	private static Cookie last(MvcResult result, String name) {
		Cookie found = null;
		for (Cookie cookie : result.getResponse().getCookies()) {
			if (cookie.getName().equals(name)) {
				found = cookie;
			}
		}
		return found;
	}
}

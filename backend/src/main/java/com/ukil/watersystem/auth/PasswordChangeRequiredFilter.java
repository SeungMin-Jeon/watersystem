package com.ukil.watersystem.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 비밀번호를 바꿔야 하는 계정(must_change_password)은 바꾸기 전까지 허용된 주소만 쓸 수 있다 (D-021).
 * 로그인할 때 세션에 표시를 남기고(LoginService), 비밀번호를 바꾸면 지운다(PasswordChangeService).
 * 요청마다 DB 를 읽지 않고 세션의 표시만 본다.
 */
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

	public static final String SESSION_ATTRIBUTE = "MUST_CHANGE_PASSWORD";

	/** 비밀번호를 바꾸기 전에도 쓸 수 있는 주소 */
	private static final Set<String> ALLOWED = Set.of("/api/auth/me", "/api/auth/password", "/api/auth/logout",
			"/api/auth/csrf", "/api/public/apartment");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		HttpSession session = request.getSession(false);
		boolean mustChange = session != null && Boolean.TRUE.equals(session.getAttribute(SESSION_ATTRIBUTE));
		if (mustChange && !ALLOWED.contains(request.getRequestURI())) {
			response.setStatus(HttpStatus.FORBIDDEN.value());
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.getWriter().write("{\"code\":\"PASSWORD_CHANGE_REQUIRED\"}");
			return;
		}
		chain.doFilter(request, response);
	}
}

package com.ukil.watersystem.config;

import com.ukil.watersystem.auth.LoginProperties;
import com.ukil.watersystem.auth.PasswordChangeRequiredFilter;
import com.ukil.watersystem.auth.PasswordPolicy;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;

/**
 * 보안 설정 (D-018). 서버 세션 + 쿠키 방식이고 세션은 PostgreSQL 에 저장한다(Spring Session JDBC).
 *
 * 화면(React)이 직접 로그인 API 를 부르므로, 로그인하지 않은 요청에는 브라우저 기본 로그인 창이나 로그인 페이지로 보내지 않고
 * 401 만 돌려준다. 화면이 401 을 받으면 로그인 화면을 보여 준다.
 */
@Configuration
@EnableConfigurationProperties(LoginProperties.class)
public class SecurityConfig {

	@Bean
	SecurityFilterChain filterChain(HttpSecurity http, CookieCsrfTokenRepository csrfTokenRepository,
			SecurityContextRepository securityContextRepository) throws Exception {
		http
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/actuator/health/**").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
				// 로그인 화면이 로그인 전에 아파트 이름과 동 목록을 받는다 (D-025)
				.requestMatchers(HttpMethod.GET, "/api/public/apartment").permitAll()
				// 역할별 API (D-003): 입주민은 자기 집 값만, 경비원은 보기만, 관리자는 고치기·계정 관리까지
				.requestMatchers("/api/resident/**").hasRole("RESIDENT")
				.requestMatchers("/api/guard/**").hasAnyRole("GUARD", "ADMIN")
				.requestMatchers("/api/admin/**").hasRole("ADMIN")
				.anyRequest().authenticated())
			// CSRF 방어: 화면은 XSRF-TOKEN 쿠키 값을 읽어 X-XSRF-TOKEN 헤더로 보낸다. 이 쿠키는 화면이 읽어야 하므로
			// HttpOnly 가 아니다. 로그인 쿠키(SESSION)는 HttpOnly 이다.
			.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
			.securityContext(context -> context.securityContextRepository(securityContextRepository))
			// 로그인 전 요청을 세션에 기억해 두지 않는다 (화면이 이동을 맡는다). 로그인하지 않은 요청마다 세션이 생기는 것도 막는다.
			.requestCache(RequestCacheConfigurer::disable)
			.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
			// 로그아웃: 세션을 지우고(spring_session 행 삭제) 204 를 돌려준다. CSRF 토큰이 필요하다.
			.logout(logout -> logout
				.logoutUrl("/api/auth/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			// 로그인 확인이 끝난 뒤, 비밀번호를 바꿔야 하는 계정이면 허용된 주소 외에는 막는다 (D-021)
			.addFilterAfter(new PasswordChangeRequiredFilter(), AuthorizationFilter.class);
		return http.build();
	}

	@Bean
	PasswordPolicy passwordPolicy(LoginProperties loginProperties) {
		return new PasswordPolicy(loginProperties.passwordMinLength());
	}

	/** 비밀번호 해시 방식. 저장 값 앞에 {bcrypt} 처럼 방식 이름이 붙어, 나중에 방식을 바꿔도 예전 해시를 읽을 수 있다. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}

	@Bean
	CookieCsrfTokenRepository csrfTokenRepository() {
		return CookieCsrfTokenRepository.withHttpOnlyFalse();
	}

	/** 로그인 정보를 세션에 저장하는 곳. 필터와 LoginService 가 같은 것을 쓴다. */
	@Bean
	SecurityContextRepository securityContextRepository() {
		return new DelegatingSecurityContextRepository(new RequestAttributeSecurityContextRepository(),
				new HttpSessionSecurityContextRepository());
	}

	/** 로그인에 성공했을 때 세션 번호를 바꾸고(세션 고정 공격 방지) CSRF 토큰을 새로 만든다. */
	@Bean
	SessionAuthenticationStrategy sessionAuthenticationStrategy(CookieCsrfTokenRepository csrfTokenRepository) {
		return new CompositeSessionAuthenticationStrategy(List.of(new ChangeSessionIdAuthenticationStrategy(),
				new CsrfAuthenticationStrategy(csrfTokenRepository)));
	}
}

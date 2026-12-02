package com.ukil.watersystem.auth;

import com.ukil.watersystem.account.AccountRepository;
import com.ukil.watersystem.setting.ApartmentSetting;
import com.ukil.watersystem.setting.ApartmentSettingRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

/**
 * 로그인 처리: 비밀번호 확인 → 실패 기록/잠금 → 세션 저장 → 로그인 유지 기간 설정.
 *
 * 이 클래스에는 @Transactional 을 붙이지 않는다. 로그인 실패는 예외로 끝나는데, 하나의 트랜잭션으로 묶으면
 * 실패 횟수 기록까지 함께 취소된다. 기록은 AccountRepository 의 메서드가 각자 트랜잭션으로 바로 저장한다.
 */
@Service
public class LoginService {

	private final AuthenticationManager authenticationManager;
	private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
	private final SecurityContextRepository securityContextRepository;
	private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder
		.getContextHolderStrategy();
	private final AccountRepository accountRepository;
	private final ApartmentSettingRepository apartmentSettingRepository;
	private final LoginProperties loginProperties;

	public LoginService(AuthenticationManager authenticationManager,
			SessionAuthenticationStrategy sessionAuthenticationStrategy,
			SecurityContextRepository securityContextRepository, AccountRepository accountRepository,
			ApartmentSettingRepository apartmentSettingRepository, LoginProperties loginProperties) {
		this.authenticationManager = authenticationManager;
		this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
		this.securityContextRepository = securityContextRepository;
		this.accountRepository = accountRepository;
		this.apartmentSettingRepository = apartmentSettingRepository;
		this.loginProperties = loginProperties;
	}

	/**
	 * 성공하면 로그인한 계정을 돌려준다. 실패하면 Spring Security 의 AuthenticationException 을 그대로 던진다
	 * (BadCredentialsException: 아이디·비밀번호 틀림, LockedException: 잠김, DisabledException: 정지된 계정).
	 */
	public AccountPrincipal login(String loginId, String password, HttpServletRequest request,
			HttpServletResponse response) {
		Authentication authentication;
		try {
			authentication = authenticationManager
				.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(loginId, password));
		}
		catch (BadCredentialsException e) {
			Instant lockUntil = Instant.now().plus(loginProperties.lockDuration());
			accountRepository.recordFailedLogin(loginId, loginProperties.maxFailedAttempts(), lockUntil);
			throw e;
		}

		AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
		accountRepository.recordSuccessfulLogin(principal.getAccountId(), Instant.now());

		// 세션 번호를 새로 바꾸고(세션 고정 공격 방지) CSRF 토큰도 새로 만든다.
		sessionAuthenticationStrategy.onAuthentication(authentication, request, response);

		// 로그인 정보를 세션에 저장한다. Spring Session 이 이것을 spring_session 테이블에 쓴다.
		SecurityContext context = securityContextHolderStrategy.createEmptyContext();
		context.setAuthentication(authentication);
		securityContextHolderStrategy.setContext(context);
		securityContextRepository.saveContext(context, request, response);

		loginKeepDuration().ifPresent(keep -> request.getSession().setMaxInactiveInterval((int) keep.toSeconds()));

		// 비밀번호를 바꿔야 하는 계정이면 세션에 표시한다. 바꾸기 전까지 PasswordChangeRequiredFilter 가 다른 기능을 막는다.
		boolean mustChangePassword = accountRepository.findById(principal.getAccountId())
			.orElseThrow()
			.isMustChangePassword();
		if (mustChangePassword) {
			request.getSession().setAttribute(PasswordChangeRequiredFilter.SESSION_ATTRIBUTE, Boolean.TRUE);
		}
		return principal;
	}

	/** 설정의 로그인 유지 기간. 아직 정하지 않았거나(비어 있음) 0이면 서버 기본값(server.servlet.session.timeout)을 쓴다. */
	private java.util.Optional<Duration> loginKeepDuration() {
		return apartmentSettingRepository.findSetting()
			.map(ApartmentSetting::getLoginKeepDays)
			.filter(days -> days > 0)
			.map(Duration::ofDays);
	}
}

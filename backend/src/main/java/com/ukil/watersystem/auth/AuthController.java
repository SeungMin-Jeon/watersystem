package com.ukil.watersystem.auth;

import com.ukil.watersystem.account.AccountRepository;
import com.ukil.watersystem.auth.AuthDtos.LoginError;
import com.ukil.watersystem.auth.AuthDtos.LoginErrorCode;
import com.ukil.watersystem.auth.AuthDtos.LoginRequest;
import com.ukil.watersystem.auth.AuthDtos.MeResponse;
import com.ukil.watersystem.auth.AuthDtos.PasswordChangeError;
import com.ukil.watersystem.auth.AuthDtos.PasswordChangeRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 API.
 * - GET  /api/auth/csrf   : CSRF 토큰 쿠키(XSRF-TOKEN)를 받는다. 로그인 전에 한 번 부른다.
 * - POST /api/auth/login  : 로그인. 성공하면 세션 쿠키(SESSION)를 받는다.
 * - GET  /api/auth/me     : 내 정보. 로그인하지 않았으면 401.
 * - POST /api/auth/password : 비밀번호 변경. 성공하면 204, 실패하면 400 과 이유 코드.
 * - POST /api/auth/logout : 로그아웃. SecurityConfig 의 logout 설정이 처리한다(이 클래스에는 없음).
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {

	private final LoginService loginService;
	private final PasswordChangeService passwordChangeService;
	private final AccountRepository accountRepository;
	private final LoginProperties loginProperties;

	AuthController(LoginService loginService, PasswordChangeService passwordChangeService,
			AccountRepository accountRepository, LoginProperties loginProperties) {
		this.loginService = loginService;
		this.passwordChangeService = passwordChangeService;
		this.accountRepository = accountRepository;
		this.loginProperties = loginProperties;
	}

	/** 토큰 값을 한 번 꺼내면 Spring Security 가 응답에 XSRF-TOKEN 쿠키를 붙인다. 화면은 이 값을 X-XSRF-TOKEN 헤더로 보낸다. */
	@GetMapping("/csrf")
	ResponseEntity<Void> csrf(CsrfToken csrfToken) {
		csrfToken.getToken();
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/login")
	ResponseEntity<?> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		try {
			AccountPrincipal principal = loginService.login(body.loginId().trim(), body.password(), request, response);
			// 로그인하면서 CSRF 토큰이 새로 바뀌었다. 새 값을 바로 쿠키로 내려보내 화면이 다시 요청하지 않아도 되게 한다.
			if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken newToken) {
				newToken.getToken();
			}
			return ResponseEntity.ok(me(principal));
		}
		catch (LockedException e) {
			return error(new LoginError(LoginErrorCode.LOCKED, loginProperties.lockDuration().toMinutes()));
		}
		catch (DisabledException e) {
			return error(new LoginError(LoginErrorCode.DISABLED, null));
		}
		catch (BadCredentialsException e) {
			return error(new LoginError(LoginErrorCode.BAD_CREDENTIALS, null));
		}
	}

	/** 세대 정보까지 한 번에 읽으므로(join fetch) 트랜잭션 없이도 안전하다. 비밀번호 변경 필요 여부는 세션이 아닌 DB 의 최신 값이다. */
	@GetMapping("/me")
	MeResponse me(@AuthenticationPrincipal AccountPrincipal principal) {
		return accountRepository.findWithUnitById(principal.getAccountId())
			.map(MeResponse::from)
			.orElseThrow();
	}

	@PostMapping("/password")
	ResponseEntity<?> changePassword(@AuthenticationPrincipal AccountPrincipal principal,
			@Valid @RequestBody PasswordChangeRequest body, HttpServletRequest request) {
		return passwordChangeService
			.change(principal.getAccountId(), body.currentPassword(), body.newPassword(), request)
			.<ResponseEntity<?>>map(code -> ResponseEntity.badRequest()
				.body(new PasswordChangeError(code,
						code == PasswordChangeService.ErrorCode.TOO_SHORT ? loginProperties.passwordMinLength() : null)))
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	private static ResponseEntity<LoginError> error(LoginError error) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
	}
}

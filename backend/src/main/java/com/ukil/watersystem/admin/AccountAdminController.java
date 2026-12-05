package com.ukil.watersystem.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ukil.watersystem.account.Role;
import com.ukil.watersystem.admin.AccountAdminService.AccountRow;
import com.ukil.watersystem.admin.AccountAdminService.ErrorCode;
import com.ukil.watersystem.auth.AccountPrincipal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 관리자 계정 관리 API (P8). 관리자만 부를 수 있다 (SecurityConfig).
 * - GET  /api/admin/accounts : 모든 계정 (아이디, 동·호수 또는 직원 이름, 잠김, 비밀번호 바꿔야 함, 마지막 로그인)
 * - POST /api/admin/accounts/{id}/password-reset : 임시 비밀번호를 만들어 한 번만 돌려준다. 자기 계정이면 409 SELF
 * - POST /api/admin/accounts/{id}/unlock : 잠금 풀기
 */
@RestController
@RequestMapping("/api/admin/accounts")
class AccountAdminController {

	@JsonInclude(JsonInclude.Include.ALWAYS)
	record AccountDto(long id, String loginId, Role role, String building, String unitNo, String displayName,
			boolean locked, Instant lockedUntil, int failedLoginCount, boolean mustChangePassword,
			Instant lastLoginAt) {
	}

	record ResetResponse(String loginId, String temporaryPassword) {
	}

	record ErrorResponse(ErrorCode code) {
	}

	private final AccountAdminService service;

	AccountAdminController(AccountAdminService service) {
		this.service = service;
	}

	@GetMapping
	List<AccountDto> list() {
		return service.list().stream().map(this::dto).toList();
	}

	/** 임시 비밀번호가 담긴 응답은 브라우저·중간 서버가 저장하지 않게 한다 */
	@PostMapping("/{id}/password-reset")
	ResponseEntity<?> resetPassword(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable long id) {
		var result = service.resetPassword(id, principal.getAccountId()).orElseThrow(AccountAdminController::notFound);
		return result.error()
			.<ResponseEntity<?>>map(code -> ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(code)))
			.orElseGet(() -> {
				var reset = result.value().orElseThrow();
				return ResponseEntity.ok()
					.cacheControl(CacheControl.noStore())
					.body(new ResetResponse(reset.loginId(), reset.temporaryPassword()));
			});
	}

	@PostMapping("/{id}/unlock")
	AccountDto unlock(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable long id) {
		var result = service.unlock(id, principal.getAccountId()).orElseThrow(AccountAdminController::notFound);
		return dto(result.value().orElseThrow());
	}

	private AccountDto dto(AccountRow a) {
		boolean locked = service.isLocked(a);
		return new AccountDto(a.id(), a.loginId(), a.role(), a.building(), a.unitNo(), a.displayName(), locked,
				locked ? a.lockedUntil() : null, a.failedLoginCount(), a.mustChangePassword(), a.lastLoginAt());
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND);
	}
}

package com.ukil.watersystem.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ukil.watersystem.account.Account;
import com.ukil.watersystem.account.Role;
import jakarta.validation.constraints.NotBlank;

/** 로그인 API 가 주고받는 값. 화면 문구는 보내지 않고 코드만 보낸다. 문구는 화면의 texts.ts 가 정한다 (D-017). */
final class AuthDtos {

	private AuthDtos() {
	}

	record LoginRequest(@NotBlank String loginId, @NotBlank String password) {
	}

	record PasswordChangeRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {
	}

	/** minLength 는 TOO_SHORT 일 때만 담는다. 화면이 "N자 이상"을 보여 줄 수 있게 한다. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record PasswordChangeError(PasswordChangeService.ErrorCode code, Integer minLength) {
	}

	/**
	 * 로그인한 계정 정보. 입주민이 아니면 buildingName, unitNo 는 비어 있다.
	 * mustChangePassword 가 true 면 화면은 비밀번호 변경으로 보내야 한다.
	 */
	record MeResponse(String loginId, Role role, String buildingName, String unitNo, boolean mustChangePassword) {

		static MeResponse from(Account account) {
			var unit = account.getUnit();
			return new MeResponse(account.getLoginId(), account.getRole(), unit == null ? null : unit.getBuildingName(),
					unit == null ? null : unit.getUnitNo(), account.isMustChangePassword());
		}
	}

	/** 로그인 실패 이유. */
	enum LoginErrorCode {
		/** 아이디 또는 비밀번호가 틀림 (어느 쪽이 틀렸는지는 알려 주지 않는다) */
		BAD_CREDENTIALS,
		/** 여러 번 틀려 잠시 잠김 */
		LOCKED,
		/** 관리자가 정지한 계정 */
		DISABLED
	}

	/** lockMinutes 는 LOCKED 일 때만 담는다. 화면이 "N분 뒤 다시"를 보여 줄 수 있게 한다. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record LoginError(LoginErrorCode code, Long lockMinutes) {
	}
}

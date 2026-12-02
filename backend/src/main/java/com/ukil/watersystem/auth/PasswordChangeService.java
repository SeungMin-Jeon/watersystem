package com.ukil.watersystem.auth;

import com.ukil.watersystem.account.Account;
import com.ukil.watersystem.account.AccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인한 사람이 자기 비밀번호를 바꾼다 (화면 R7, D-021). */
@Service
public class PasswordChangeService {

	/** 실패 이유. 화면 문구는 texts.ts 가 정한다 (D-017). */
	public enum ErrorCode {
		/** 현재 비밀번호가 틀림 */
		CURRENT_PASSWORD_MISMATCH,
		/** 새 비밀번호가 현재 비밀번호와 같음 */
		SAME_AS_CURRENT,
		TOO_SHORT,
		TOO_LONG,
		REPEATED_CHARACTERS,
		SEQUENTIAL_CHARACTERS,
		CONTAINS_ACCOUNT_INFO
	}

	private final AccountRepository accountRepository;
	private final PasswordEncoder passwordEncoder;
	private final PasswordPolicy passwordPolicy;
	private final FindByIndexNameSessionRepository<? extends Session> sessionRepository;

	public PasswordChangeService(AccountRepository accountRepository, PasswordEncoder passwordEncoder,
			PasswordPolicy passwordPolicy, FindByIndexNameSessionRepository<? extends Session> sessionRepository) {
		this.accountRepository = accountRepository;
		this.passwordEncoder = passwordEncoder;
		this.passwordPolicy = passwordPolicy;
		this.sessionRepository = sessionRepository;
	}

	/**
	 * 비밀번호를 바꾼다. 성공하면 비어 있는 값을, 실패하면 이유를 돌려준다.
	 *
	 * 트랜잭션 하나로 묶는다: 계정을 읽고 → 확인하고 → 해시를 바꾸는 사이에 중간에 실패하면 아무것도 바뀌지 않는다.
	 * Account 의 값을 바꾸기만 하면 메서드가 끝날 때 JPA 가 UPDATE 를 보낸다(변경 감지).
	 */
	@Transactional
	public Optional<ErrorCode> change(Long accountId, String currentPassword, String newPassword,
			HttpServletRequest request) {
		Account account = accountRepository.findWithUnitById(accountId).orElseThrow();

		if (!passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
			return Optional.of(ErrorCode.CURRENT_PASSWORD_MISMATCH);
		}
		String unitNo = account.getUnit() == null ? null : account.getUnit().getUnitNo();
		Optional<PasswordPolicy.Violation> violation = passwordPolicy.check(newPassword, account.getLoginId(), unitNo);
		if (violation.isPresent()) {
			return Optional.of(ErrorCode.valueOf(violation.get().name()));
		}
		if (passwordEncoder.matches(newPassword, account.getPasswordHash())) {
			return Optional.of(ErrorCode.SAME_AS_CURRENT);
		}

		account.changePassword(passwordEncoder.encode(newPassword));

		HttpSession currentSession = request.getSession();
		currentSession.removeAttribute(PasswordChangeRequiredFilter.SESSION_ATTRIBUTE);
		logOutOtherDevices(account.getLoginId(), currentSession.getId());
		return Optional.empty();
	}

	/** 같은 아이디로 로그인해 있는 다른 기기의 세션을 DB 에서 지운다. 지금 쓰는 세션은 남긴다. */
	private void logOutOtherDevices(String loginId, String currentSessionId) {
		sessionRepository.findByPrincipalName(loginId)
			.keySet()
			.stream()
			.filter(id -> !id.equals(currentSessionId))
			.forEach(sessionRepository::deleteById);
	}
}

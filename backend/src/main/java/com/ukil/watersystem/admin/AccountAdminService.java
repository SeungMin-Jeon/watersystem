package com.ukil.watersystem.admin;

import com.ukil.watersystem.account.Role;
import com.ukil.watersystem.audit.AuditLog;
import com.ukil.watersystem.audit.AuditLog.Action;
import com.ukil.watersystem.auth.PasswordPolicy;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 계정 관리 (P8, D-036). 비밀번호를 잊었거나 잠긴 입주민을 돕는다.
 *
 * - 비밀번호 새로 만들기: 임시 비밀번호(숫자 8자리)를 만들어 한 번만 돌려준다. DB 에는 해시만 남는다.
 *   다음 로그인 때 새 비밀번호로 바꾸게 하고(must_change_password), 잠금도 함께 풀고, 로그인해 있던 기기는 모두 끊는다.
 * - 잠금 풀기: 틀린 횟수를 0으로, 잠긴 시각을 지운다. 비밀번호는 그대로다.
 * - 둘 다 변경 이력에 남긴다(비밀번호 값은 남기지 않는다).
 * - 자기 계정은 여기서 바꾸지 않는다. 자기 비밀번호는 "비밀번호 바꾸기"로 바꾼다.
 */
@Service
class AccountAdminService {

	enum ErrorCode {
		/** 자기 계정 */
		SELF
	}

	/** 계정 한 줄. 직원이면 building·unitNo 가 비어 있고 displayName 이 있다 */
	record AccountRow(long id, String loginId, Role role, String building, String unitNo, String displayName,
			int failedLoginCount, Instant lockedUntil, boolean mustChangePassword, Instant lastLoginAt) {
	}

	record Reset(String loginId, String temporaryPassword) {
	}

	/** 임시 비밀번호 자릿수. 숫자만: 고령 입주민이 한/영 전환 없이 바로 칠 수 있다 (D-021 은 숫자만도 허용) */
	static final int TEMPORARY_LENGTH = 8;

	private final JdbcClient jdbc;
	private final PasswordEncoder passwordEncoder;
	private final PasswordPolicy passwordPolicy;
	private final FindByIndexNameSessionRepository<? extends Session> sessionRepository;
	private final AuditLog auditLog;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	AccountAdminService(JdbcClient jdbc, PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy,
			FindByIndexNameSessionRepository<? extends Session> sessionRepository, AuditLog auditLog, Clock clock) {
		this.jdbc = jdbc;
		this.passwordEncoder = passwordEncoder;
		this.passwordPolicy = passwordPolicy;
		this.sessionRepository = sessionRepository;
		this.auditLog = auditLog;
		this.clock = clock;
	}

	/** 모든 계정: 직원 먼저, 그다음 동·호수 순서 */
	@Transactional(readOnly = true)
	List<AccountRow> list() {
		return jdbc.sql(SELECT + """
				 ORDER BY (a.role = 'RESIDENT'), u.building_name, u.unit_no::int, a.login_id
				""").query((rs, i) -> row(rs)).list();
	}

	Optional<AccountRow> find(long accountId) {
		return jdbc.sql(SELECT + " WHERE a.id = :id").param("id", accountId).query((rs, i) -> row(rs)).optional();
	}

	/** 계정이 없으면 비어 있다(404). 자기 계정이면 SELF */
	@Transactional
	Optional<Result<Reset>> resetPassword(long accountId, long adminId) {
		Optional<AccountRow> found = lock(accountId);
		if (found.isEmpty()) {
			return Optional.empty();
		}
		AccountRow account = found.get();
		if (account.id() == adminId) {
			return Optional.of(Result.fail(ErrorCode.SELF));
		}
		String temporary = temporaryPassword(account);
		jdbc.sql("""
				UPDATE account
				   SET password_hash = :hash, must_change_password = true, failed_login_count = 0, locked_until = NULL
				 WHERE id = :id
				""").param("hash", passwordEncoder.encode(temporary)).param("id", accountId).update();
		logOutEverywhere(account.loginId());
		auditLog.account(adminId, Role.ADMIN, Action.PASSWORD_RESET, unitId(accountId), account.loginId());
		return Optional.of(Result.ok(new Reset(account.loginId(), temporary)));
	}

	/** 계정이 없으면 비어 있다(404). 잠겨 있지 않아도 틀린 횟수를 0으로 돌린다 */
	@Transactional
	Optional<Result<AccountRow>> unlock(long accountId, long adminId) {
		Optional<AccountRow> found = lock(accountId);
		if (found.isEmpty()) {
			return Optional.empty();
		}
		jdbc.sql("UPDATE account SET failed_login_count = 0, locked_until = NULL WHERE id = :id")
			.param("id", accountId)
			.update();
		auditLog.account(adminId, Role.ADMIN, Action.ACCOUNT_UNLOCK, unitId(accountId), found.get().loginId());
		return Optional.of(Result.ok(find(accountId).orElseThrow()));
	}

	boolean isLocked(AccountRow row) {
		return row.lockedUntil() != null && row.lockedUntil().isAfter(clock.instant());
	}

	/**
	 * 숫자 8자리. 비밀번호 규칙(D-021: 반복·연속·호수 포함 거절)을 통과할 때까지 다시 뽑는다.
	 * SecureRandom: 예측할 수 없는 난수. 일반 Random 은 앞의 값으로 다음 값을 짐작할 수 있다.
	 */
	private String temporaryPassword(AccountRow account) {
		while (true) {
			StringBuilder sb = new StringBuilder(TEMPORARY_LENGTH);
			for (int i = 0; i < TEMPORARY_LENGTH; i++) {
				sb.append(random.nextInt(10));
			}
			String candidate = sb.toString();
			if (passwordPolicy.check(candidate, account.loginId(), account.unitNo()).isEmpty()) {
				return candidate;
			}
		}
	}

	/** 이 아이디로 로그인해 있던 모든 기기의 세션을 지운다. 다음에 열면 로그인 화면으로 간다 */
	private void logOutEverywhere(String loginId) {
		sessionRepository.findByPrincipalName(loginId).keySet().forEach(sessionRepository::deleteById);
	}

	/** 같은 계정을 두 관리자가 동시에 다뤄도 차례로 처리되게 줄을 잠근다 */
	private Optional<AccountRow> lock(long accountId) {
		Optional<Long> id = jdbc.sql("SELECT id FROM account WHERE id = :id FOR UPDATE")
			.param("id", accountId)
			.query(Long.class)
			.optional();
		return id.flatMap(this::find);
	}

	private Long unitId(long accountId) {
		return jdbc.sql("SELECT unit_id FROM account WHERE id = :id").param("id", accountId).query(Long.class).single();
	}

	private static final String SELECT = """
			SELECT a.id, a.login_id, a.role, u.building_name, u.unit_no, a.display_name, a.failed_login_count,
			       a.locked_until, a.must_change_password, a.last_login_at
			  FROM account a LEFT JOIN unit u ON u.id = a.unit_id
			""";

	private static AccountRow row(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new AccountRow(rs.getLong(1), rs.getString(2), Role.valueOf(rs.getString(3)), rs.getString(4),
				rs.getString(5), rs.getString(6), rs.getInt(7), instant(rs, 8), rs.getBoolean(9), instant(rs, 10));
	}

	private static Instant instant(java.sql.ResultSet rs, int column) throws java.sql.SQLException {
		var value = rs.getObject(column, java.time.OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

	/** 성공이면 value, 실패면 error */
	record Result<T>(Optional<T> value, Optional<ErrorCode> error) {

		static <T> Result<T> ok(T value) {
			return new Result<>(Optional.of(value), Optional.empty());
		}

		static <T> Result<T> fail(ErrorCode error) {
			return new Result<>(Optional.empty(), Optional.of(error));
		}
	}
}

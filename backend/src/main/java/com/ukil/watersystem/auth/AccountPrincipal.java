package com.ukil.watersystem.auth;

import com.ukil.watersystem.account.Role;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * 로그인한 사람. 로그인에 성공하면 세션(spring_session 테이블)에 저장된다.
 * 세션은 DB 에 바이트로 저장되므로 단순한 값만 담는다. 바뀔 수 있는 정보(비밀번호 변경 필요 여부 등)는 매번 DB 에서 읽는다.
 */
public final class AccountPrincipal implements UserDetails, CredentialsContainer {

	@Serial
	private static final long serialVersionUID = 1L;

	private final Long accountId;
	private final String loginId;
	private final Role role;
	private final boolean enabled;
	private final boolean accountNonLocked;
	private String passwordHash;

	AccountPrincipal(Long accountId, String loginId, String passwordHash, Role role, boolean enabled,
			boolean accountNonLocked) {
		this.accountId = accountId;
		this.loginId = loginId;
		this.passwordHash = passwordHash;
		this.role = role;
		this.enabled = enabled;
		this.accountNonLocked = accountNonLocked;
	}

	public Long getAccountId() {
		return accountId;
	}

	public Role getRole() {
		return role;
	}

	@Override
	public String getUsername() {
		return loginId;
	}

	@Override
	public String getPassword() {
		return passwordHash;
	}

	/** Spring Security 가 비밀번호 확인 후 호출한다. 세션에 비밀번호 해시가 남지 않게 지운다. */
	@Override
	public void eraseCredentials() {
		passwordHash = null;
	}

	/** 권한 이름은 ROLE_RESIDENT, ROLE_GUARD, ROLE_ADMIN. 역할별 접근 제어에 쓴다. */
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
	}

	@Override
	public boolean isEnabled() {
		return enabled;
	}

	@Override
	public boolean isAccountNonLocked() {
		return accountNonLocked;
	}
}

package com.ukil.watersystem.auth;

import com.ukil.watersystem.account.AccountRepository;
import java.time.Instant;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Spring Security 가 로그인할 때 아이디로 계정을 찾는 곳. */
@Service
public class AccountUserDetailsService implements UserDetailsService {

	private final AccountRepository accountRepository;

	public AccountUserDetailsService(AccountRepository accountRepository) {
		this.accountRepository = accountRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String loginId) {
		return accountRepository.findByLoginId(loginId)
			.map(a -> new AccountPrincipal(a.getId(), a.getLoginId(), a.getPasswordHash(), a.getRole(),
					a.isEnabled(), !a.isLockedAt(Instant.now())))
			// 없는 아이디라는 사실은 밖으로 알리지 않는다. Spring Security 가 "아이디 또는 비밀번호가 틀림"으로 바꿔 준다.
			.orElseThrow(() -> new UsernameNotFoundException("계정 없음"));
	}
}

package com.ukil.watersystem.account;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface AccountRepository extends JpaRepository<Account, Long> {

	Optional<Account> findByLoginId(String loginId);

	/** 세대 정보까지 한 번에 읽는다 (내 정보 조회용). */
	@Query("select a from Account a left join fetch a.unit where a.id = :id")
	Optional<Account> findWithUnitById(@Param("id") Long id);

	/**
	 * 로그인 실패를 1회 기록한다. 이번 실패로 maxAttempts 에 닿으면 lockUntil 까지 잠그고 횟수를 0으로 되돌린다 (D-020).
	 *
	 * 읽고(횟수 확인) → 계산하고 → 쓰는 대신 UPDATE 한 문장으로 처리한다. 같은 계정에 동시에 두 번 틀려도
	 * DB 가 한 줄씩 차례로 고치므로 횟수가 빠지지 않는다.
	 *
	 * 로그인 시도와 별도의 트랜잭션으로 바로 저장한다. 로그인은 실패(예외)로 끝나므로 같은 트랜잭션에 묶이면 기록도 함께 취소된다.
	 * 없는 아이디면 고칠 줄이 없어 아무 일도 일어나지 않는다.
	 */
	@Transactional
	@Modifying
	@Query(value = """
			UPDATE account
			   SET failed_login_count = CASE WHEN failed_login_count + 1 >= :maxAttempts THEN 0
			                                 ELSE failed_login_count + 1 END,
			       locked_until       = CASE WHEN failed_login_count + 1 >= :maxAttempts THEN :lockUntil
			                                 ELSE locked_until END
			 WHERE login_id = :loginId
			""", nativeQuery = true)
	int recordFailedLogin(@Param("loginId") String loginId, @Param("maxAttempts") int maxAttempts,
			@Param("lockUntil") Instant lockUntil);

	/** 로그인 성공: 틀린 횟수와 잠금을 지우고 마지막 로그인 시각을 남긴다. */
	@Transactional
	@Modifying
	@Query(value = """
			UPDATE account
			   SET failed_login_count = 0,
			       locked_until       = NULL,
			       last_login_at      = :now
			 WHERE id = :id
			""", nativeQuery = true)
	int recordSuccessfulLogin(@Param("id") Long id, @Param("now") Instant now);
}

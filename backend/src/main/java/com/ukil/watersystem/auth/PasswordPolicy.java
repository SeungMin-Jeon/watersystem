package com.ukil.watersystem.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * 비밀번호 규칙 (D-021, 데모용 잠정). 스프링 없이 동작하는 순수한 규칙이라 단위 테스트로 바로 확인할 수 있다.
 * 현재 비밀번호와 같은지는 해시 비교가 필요해 PasswordChangeService 가 따로 본다.
 */
public final class PasswordPolicy {

	/** bcrypt 는 앞 72바이트까지만 쓴다. 그보다 길면 뒷부분이 무시되므로 받지 않는다. */
	static final int MAX_BYTES = 72;

	public enum Violation {
		/** 너무 짧음 */
		TOO_SHORT,
		/** 너무 긺 */
		TOO_LONG,
		/** 같은 문자만 반복 (111111) */
		REPEATED_CHARACTERS,
		/** 연속된 숫자·문자 (123456, 654321, abcdef) */
		SEQUENTIAL_CHARACTERS,
		/** 아이디나 호수가 들어 있음 (ga501, 501501) */
		CONTAINS_ACCOUNT_INFO
	}

	private final int minLength;

	public PasswordPolicy(int minLength) {
		this.minLength = minLength;
	}

	public int getMinLength() {
		return minLength;
	}

	/**
	 * @param loginId 계정 아이디
	 * @param unitNo  입주민이면 호수(`501`), 아니면 null
	 * @return 어긴 규칙. 문제가 없으면 비어 있다.
	 */
	public Optional<Violation> check(String password, String loginId, String unitNo) {
		if (password.codePointCount(0, password.length()) < minLength) {
			return Optional.of(Violation.TOO_SHORT);
		}
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			return Optional.of(Violation.TOO_LONG);
		}
		String lower = password.toLowerCase(Locale.ROOT);
		if (isRepeated(lower)) {
			return Optional.of(Violation.REPEATED_CHARACTERS);
		}
		if (isSequential(lower)) {
			return Optional.of(Violation.SEQUENTIAL_CHARACTERS);
		}
		if (lower.contains(loginId.toLowerCase(Locale.ROOT)) || (unitNo != null && lower.contains(unitNo))) {
			return Optional.of(Violation.CONTAINS_ACCOUNT_INFO);
		}
		return Optional.empty();
	}

	private static boolean isRepeated(String s) {
		return s.chars().distinct().count() == 1;
	}

	/** 전체가 1씩 커지거나(123456, abcdef) 1씩 작아지는(654321) 숫자·영문이면 연속이다. */
	private static boolean isSequential(String s) {
		if (!s.chars().allMatch(c -> (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z'))) {
			return false;
		}
		int step = s.charAt(1) - s.charAt(0);
		if (step != 1 && step != -1) {
			return false;
		}
		for (int i = 2; i < s.length(); i++) {
			if (s.charAt(i) - s.charAt(i - 1) != step) {
				return false;
			}
		}
		return true;
	}
}

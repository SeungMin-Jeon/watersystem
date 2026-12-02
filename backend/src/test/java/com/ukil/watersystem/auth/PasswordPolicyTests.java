package com.ukil.watersystem.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.ukil.watersystem.auth.PasswordPolicy.Violation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 비밀번호 규칙 단위 테스트 (D-021). 스프링·DB 없이 규칙만 확인하므로 바로 끝난다. */
class PasswordPolicyTests {

	private final PasswordPolicy policy = new PasswordPolicy(6);

	@ParameterizedTest(name = "{0} 은 통과")
	@ValueSource(strings = { "482915", "water9", "sky7531", "한강물흐름이", "1357912" })
	@DisplayName("규칙을 지킨 비밀번호는 통과한다")
	void valid(String password) {
		assertThat(policy.check(password, "ga501", "501")).isEmpty();
	}

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({
			"48291, TOO_SHORT",
			"111111, REPEATED_CHARACTERS",
			"aaaaaaa, REPEATED_CHARACTERS",
			"123456, SEQUENTIAL_CHARACTERS",
			"654321, SEQUENTIAL_CHARACTERS",
			"abcdef, SEQUENTIAL_CHARACTERS",
			"ga501ga, CONTAINS_ACCOUNT_INFO",
			"GA501!!, CONTAINS_ACCOUNT_INFO",
			"501501, CONTAINS_ACCOUNT_INFO",
			"7501948, CONTAINS_ACCOUNT_INFO" })
	@DisplayName("흔한 값과 짧은 값은 거절한다")
	void invalid(String password, Violation expected) {
		assertThat(policy.check(password, "ga501", "501")).contains(expected);
	}

	@Test
	@DisplayName("경비원·관리자는 호수가 없으므로 아이디만 본다")
	void staffHasNoUnitNo() {
		assertThat(policy.check("501501", "guard1", null)).isEmpty();
		assertThat(policy.check("guard1!", "guard1", null)).contains(Violation.CONTAINS_ACCOUNT_INFO);
	}

	@Test
	@DisplayName("72바이트를 넘으면 거절한다 (한글 24자 = 72바이트, 25자 = 75바이트)")
	void tooLong() {
		String korean24 = "가나다라마바사아자차카타파하거너더러머버서어저처";
		assertThat(policy.check(korean24, "ga501", "501")).isEmpty();
		assertThat(policy.check(korean24 + "커", "ga501", "501")).contains(Violation.TOO_LONG);
	}
}

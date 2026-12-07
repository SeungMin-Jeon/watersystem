package com.ukil.watersystem.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ukil.watersystem.config.TimeConfig;
import com.ukil.watersystem.reading.ReadingStore.Previous;
import com.ukil.watersystem.reading.ReadingStore.Review;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 검침 업무 규칙 (D-037). 서버·DB 없이 규칙 코드만 바로 불러 보는 단위 테스트라 1초 안에 끝난다.
 * API 테스트(…ApiTests)는 "화면이 부르는 길 전체"를, 여기서는 "규칙 하나의 경계값"을 촘촘히 본다.
 */
class ReadingRulesTests {

	@Nested
	@DisplayName("자동 부과 계산: 직전 값 + 가산량, 넘치면 0부터 (D-004, D-015)")
	class Penalty {

		@ParameterizedTest(name = "직전 {0} + {1} → {2} (0부터 다시 셈: {3})")
		@CsvSource({
				"1234, 30, 1264, false",
				"9969, 30, 9999, false", // 딱 9999 까지는 그대로
				"9970, 30,    0, true", //  10000 이 되면 0
				"9980, 30,   10, true", //  문서의 예
				"   0,  0,    0, false",
		})
		void fourDigits(int previous, int amount, int expected, boolean rolledOver) {
			PenaltyRule.Result result = PenaltyRule.apply(previous, amount, 4);
			assertThat(result.value()).isEqualTo(expected);
			assertThat(result.rolledOver()).isEqualTo(rolledOver);
		}

		@Test
		@DisplayName("자릿수는 설정 값이다: 5자리 계량기면 9980 + 30 은 넘치지 않는다 (D-005)")
		void digitsComeFromSettings() {
			assertThat(PenaltyRule.apply(9980, 30, 5)).isEqualTo(new PenaltyRule.Result(10010, false));
		}

		@Test
		@DisplayName("계량기에 있을 수 없는 직전 값이나 음수 가산량은 계산하지 않고 알린다")
		void rejectsImpossibleInput() {
			assertThatThrownBy(() -> PenaltyRule.apply(10000, 30, 4)).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> PenaltyRule.apply(-1, 30, 4)).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> PenaltyRule.apply(1234, -30, 4)).isInstanceOf(IllegalArgumentException.class);
		}
	}

	@Nested
	@DisplayName("확인 필요 판정: 직전 값보다 작으면 막지 않고 표시만 (D-012)")
	class ReviewRule {

		private static final Optional<Previous> LAST_MONTH = Optional.of(new Previous(LocalDate.of(2026, 11, 1),
				new BigDecimal("1234")));

		@ParameterizedTest(name = "직전 1234, 이번 {0} → {1}")
		@CsvSource({ "1233, NEEDS_REVIEW", "0, NEEDS_REVIEW", "1234, NONE", "1235, NONE", "9999, NONE" })
		void comparedWithPrevious(String value, String status) {
			Review review = Review.compare(new BigDecimal(value), LAST_MONTH);
			assertThat(review.status()).isEqualTo(status);
			assertThat(review.reason()).isEqualTo(status.equals("NONE") ? null : "DECREASED");
		}

		@Test
		@DisplayName("소수점 표기만 다른 같은 값(1234.000)은 작아진 것이 아니다")
		void sameValueDifferentScale() {
			assertThat(Review.compare(new BigDecimal("1234.000"), LAST_MONTH)).isEqualTo(Review.NONE);
		}

		@Test
		@DisplayName("비교할 직전 값이 없으면(첫 기록) 표시하지 않는다")
		void noPrevious() {
			assertThat(Review.compare(new BigDecimal("5"), Optional.empty())).isEqualTo(Review.NONE);
		}
	}

	@Nested
	@DisplayName("기한 판정: 적는 기간 전 / 적는 기간 / 기한 지남")
	class Deadline {

		// 2026년 12월 회차: 12월 1일 0시에 열리고 12월 10일 23:59:59(한국 시각)에 마감
		private final Instant opens = Instant.parse("2026-11-30T15:00:00Z");
		private final Instant deadline = Instant.parse("2026-12-10T14:59:59Z");
		private final Period period = new Period(1, LocalDate.of(2026, 12, 1), opens, deadline, null);

		@ParameterizedTest(name = "{0} → {1}")
		@CsvSource({
				"2026-11-30T14:59:59Z, BEFORE_OPEN", // 열리기 1초 전
				"2026-11-30T15:00:00Z, OPEN", //        열리는 그 순간부터 적을 수 있다
				"2026-12-05T03:00:00Z, OPEN",
				"2026-12-10T14:59:59Z, OPEN", //        마감 시각 그 순간까지는 적을 수 있다
				"2026-12-10T15:00:00Z, CLOSED", //      1초라도 지나면 마감
		})
		void phase(String now, Period.Phase expected) {
			assertThat(period.phaseAt(Instant.parse(now))).isEqualTo(expected);
		}

		@Test
		@DisplayName("기한 날짜는 한국 시각으로 센다: 마감이 UTC 로는 10일 오후여도 한국 날짜 10일")
		void deadlineDateInKorea() {
			assertThat(period.deadlineDate(TimeConfig.ZONE)).isEqualTo(LocalDate.of(2026, 12, 10));
			assertThat(period.label()).isEqualTo("2026-12");
		}

		@Test
		@DisplayName("자동 부과 예정일 = 기한 날짜 + 설정한 날 수. 부과를 쓰지 않으면 비어 있다")
		void penaltyDate() {
			LocalDate deadlineDate = LocalDate.of(2026, 12, 10);
			assertThat(settings(3).penaltyDate(deadlineDate)).isEqualTo(LocalDate.of(2026, 12, 13));
			assertThat(settings(null).penaltyDate(deadlineDate)).isNull();
		}
	}

	@Nested
	@DisplayName("계량기에 적힐 수 있는 값: 0 이상, 4자리 안, 소수점 없음 (D-013)")
	class Fits {

		@ParameterizedTest(name = "{0} 은 받는다")
		@ValueSource(strings = { "0", "1", "1234", "9999", "1234.0", "1234.000" })
		void accepted(String value) {
			assertThat(settings(3).fits(new BigDecimal(value))).isTrue();
		}

		@ParameterizedTest(name = "{0} 은 받지 않는다")
		@ValueSource(strings = { "10000", "-1", "12.5", "0.1", "99999" })
		void rejected(String value) {
			assertThat(settings(3).fits(new BigDecimal(value))).isFalse();
		}
	}

	/** 4자리, 소수점 없음, 가산량 30 */
	private static MeterSettings settings(Integer penaltyAfterDays) {
		return new MeterSettings("m³", 4, 0, penaltyAfterDays, penaltyAfterDays == null ? null : 30);
	}
}

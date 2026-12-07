package com.ukil.watersystem.reading;

/**
 * 자동 부과 계산 (D-004, D-015). 안 적은 집에는 직전에 적힌 값 + 가산량을 적는다.
 * 그 값이 계량기 자릿수를 넘으면 계량기처럼 0부터 다시 센다(4자리: 9980 + 30 → 10). 이때는 "확인 필요(ROLLOVER)"를 붙인다.
 *
 * 지금은 데모용 가짜 데이터(DevFakeReadings)가 쓰고, 운영 단계의 자동 부과 배치(M3)도 이 규칙을 쓴다.
 */
public final class PenaltyRule {

	/** @param rolledOver 0부터 다시 셌으면 true */
	public record Result(int value, boolean rolledOver) {
	}

	private PenaltyRule() {
	}

	/**
	 * @param previous 직전에 적힌 값 (0 이상, 자릿수 안)
	 * @param amount 가산량 (0 이상)
	 * @param digits 계량기 자릿수 (4면 0 ~ 9999)
	 */
	public static Result apply(int previous, int amount, int digits) {
		int max = (int) Math.pow(10, digits);
		if (previous < 0 || previous >= max || amount < 0) {
			throw new IllegalArgumentException("previous=%d amount=%d digits=%d".formatted(previous, amount, digits));
		}
		int sum = previous + amount;
		return sum >= max ? new Result(sum % max, true) : new Result(sum, false);
	}
}

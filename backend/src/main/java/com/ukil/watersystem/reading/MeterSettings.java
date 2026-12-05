package com.ukil.watersystem.reading;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * 검침에 쓰는 아파트 설정 (apartment_setting, D-005·D-013). 단위 이름, 자릿수, 자동 부과 규칙.
 *
 * @param penaltyAfterDays 기한 며칠 뒤에 자동 부과하는지. 부과를 쓰지 않거나 정하지 않았으면 비어 있다
 */
public record MeterSettings(String unitLabel, int digits, int decimalPlaces, Integer penaltyAfterDays,
		Integer penaltyAmount) {

	static MeterSettings load(JdbcClient jdbc) {
		return jdbc.sql("""
				SELECT meter_unit_label, meter_digits, meter_decimal_places,
				       CASE WHEN penalty_enabled THEN penalty_after_days END AS penalty_after_days,
				       CASE WHEN penalty_enabled THEN penalty_amount END AS penalty_amount
				  FROM apartment_setting WHERE id = 1
				""")
			.query((rs, i) -> new MeterSettings(rs.getString(1), rs.getInt(2), rs.getInt(3),
					(Integer) rs.getObject(4), (Integer) rs.getObject(5)))
			.single();
	}

	/** 계량기에 적힐 수 있는 값인지: 0 이상, 자릿수 안, 소수점 자리 안 (4자리면 0 ~ 9999) */
	public boolean fits(BigDecimal value) {
		return value.signum() >= 0 && value.stripTrailingZeros().scale() <= decimalPlaces
				&& value.compareTo(BigDecimal.TEN.pow(digits)) < 0;
	}

	/** 화면에 보낼 값. DB 는 소수 셋째 자리까지 저장하므로(1234.000) 설정의 소수점 자리로 맞춘다 (1234) */
	public BigDecimal display(BigDecimal value) {
		return value == null ? null : value.setScale(decimalPlaces, java.math.RoundingMode.UNNECESSARY);
	}

	/** 자동 부과 예정일: 기한 날짜 + 며칠. 부과를 쓰지 않으면 비어 있다 */
	public LocalDate penaltyDate(LocalDate deadlineDate) {
		return penaltyAfterDays == null ? null : deadlineDate.plusDays(penaltyAfterDays);
	}
}

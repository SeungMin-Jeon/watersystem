package com.ukil.watersystem.reading;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * 검침 회차 한 달 (reading_period).
 *
 * @param yearMonth 그달 1일 (2026-12-01)
 */
public record Period(long id, LocalDate yearMonth, Instant opensAt, Instant deadlineAt, Instant penaltyAppliedAt) {

	/** 적는 기간 전 / 적는 기간 / 기한 지남 */
	public enum Phase {
		BEFORE_OPEN, OPEN, CLOSED
	}

	public Phase phaseAt(Instant now) {
		if (now.isBefore(opensAt)) {
			return Phase.BEFORE_OPEN;
		}
		return now.isAfter(deadlineAt) ? Phase.CLOSED : Phase.OPEN;
	}

	/** 화면과 변경 이력에 쓰는 이름 (2026-12) */
	public String label() {
		return YearMonth.from(yearMonth).toString();
	}

	public LocalDate deadlineDate(ZoneId zone) {
		return deadlineAt.atZone(zone).toLocalDate();
	}
}

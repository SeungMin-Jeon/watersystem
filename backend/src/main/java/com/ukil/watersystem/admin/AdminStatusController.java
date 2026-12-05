package com.ukil.watersystem.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ukil.watersystem.config.TimeConfig;
import com.ukil.watersystem.reading.MonthStatusService;
import com.ukil.watersystem.reading.MonthStatusService.MonthStatus;
import com.ukil.watersystem.reading.MonthStatusService.UnitStatus;
import com.ukil.watersystem.reading.Period;
import com.ukil.watersystem.reading.WrittenBy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 관리자 검침 현황 API (P6). 관리자만 부를 수 있다 (SecurityConfig).
 * - GET /api/admin/status?month=2026-11 : 한 회차의 전 세대 (이번 값, 지난 값, 쓴 양, 누가 적었는지, 확인 필요).
 *   month 가 없으면 이번 달. 화면이 요약(제출률, 동별, 확인 필요 수)과 거르기를 이 목록으로 만든다.
 */
@RestController
class AdminStatusController {

	/**
	 * @param usage 이번 값 − 지난 값. 지난 값이 없거나 값이 줄었으면 비어 있다 (D-032 와 같은 규칙)
	 * @param needsReview 확인 필요(D-012). reviewReason 은 DECREASED·LARGE_JUMP·ROLLOVER
	 */
	record UnitDto(long unitId, String building, String unitNo, BigDecimal value, BigDecimal previousValue,
			BigDecimal usage, WrittenBy writtenBy, Instant submittedAt, Instant updatedAt, boolean needsReview,
			String reviewReason) {

		static UnitDto from(UnitStatus u) {
			boolean needsReview = "NEEDS_REVIEW".equals(u.reviewStatus());
			return new UnitDto(u.unitId(), u.building(), u.unitNo(), u.value(), u.previousValue(), usage(u),
					u.writtenBy(), u.submittedAt(), u.updatedAt(), needsReview, needsReview ? u.reviewReason() : null);
		}

		private static BigDecimal usage(UnitStatus u) {
			if (u.value() == null || u.previousValue() == null || u.value().compareTo(u.previousValue()) < 0) {
				return null;
			}
			return u.value().subtract(u.previousValue());
		}
	}

	/**
	 * @param months 회차가 있는 달 (오래된 것부터). 화면의 "지난달 보기"에 쓴다
	 * @param penaltyDate 안 낸 집에 자동으로 적히는 날. 부과를 쓰지 않으면 비어 있다
	 * @param penaltyAppliedAt 자동 부과를 마친 시각. 아직이면 비어 있다
	 * @param phase 비어 있으면 그달 회차가 없다
	 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	record StatusResponse(String yearMonth, List<String> months, Instant opensAt, Instant deadlineAt,
			LocalDate penaltyDate, Integer penaltyAmount, Instant penaltyAppliedAt, Period.Phase phase,
			Instant loadedAt, String unitLabel, int meterDigits, List<UnitDto> units) {

		static StatusResponse from(MonthStatus s, List<String> months) {
			Period p = s.period();
			return new StatusResponse(p.label(), months, p.opensAt(), p.deadlineAt(),
					s.settings().penaltyDate(p.deadlineDate(TimeConfig.ZONE)), s.settings().penaltyAmount(),
					p.penaltyAppliedAt(), s.phase(), s.loadedAt(), s.settings().unitLabel(), s.settings().digits(),
					s.units().stream().map(UnitDto::from).toList());
		}

		static StatusResponse empty(YearMonth month, List<String> months, Instant now) {
			return new StatusResponse(month.toString(), months, null, null, null, null, null, null, now, null, 0,
					List.of());
		}
	}

	private final MonthStatusService service;
	private final Clock clock;

	AdminStatusController(MonthStatusService service, Clock clock) {
		this.service = service;
		this.clock = clock;
	}

	@GetMapping("/api/admin/status")
	StatusResponse status(@RequestParam(required = false) String month) {
		LocalDate yearMonth = month == null ? service.thisMonth() : parse(month);
		List<String> months = service.months();
		return service.status(yearMonth)
			.map(s -> StatusResponse.from(s, months))
			.orElseGet(() -> StatusResponse.empty(YearMonth.from(yearMonth), months, clock.instant()));
	}

	private static LocalDate parse(String month) {
		try {
			return YearMonth.parse(month).atDay(1);
		}
		catch (DateTimeParseException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "month 는 2026-11 모양");
		}
	}
}

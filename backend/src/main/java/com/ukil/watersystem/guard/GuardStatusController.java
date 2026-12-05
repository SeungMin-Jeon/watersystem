package com.ukil.watersystem.guard;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ukil.watersystem.reading.MonthStatusService;
import com.ukil.watersystem.reading.MonthStatusService.MonthStatus;
import com.ukil.watersystem.reading.Period;
import com.ukil.watersystem.reading.WrittenBy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 경비원 세대 현황 API (P5). 경비원·관리자가 부를 수 있다 (SecurityConfig). 보기만 한다 (D-003).
 * - GET /api/guard/status : 이번 달 전 세대의 낸 집 / 안 낸 집, 낸 값과 시각
 *
 * 경비원에게 필요한 것만 보낸다. 직전 값·확인 필요 같은 관리용 정보는 관리자 API 에 있다.
 */
@RestController
class GuardStatusController {

	record UnitDto(String building, String unitNo, int floor, BigDecimal value, Instant submittedAt,
			WrittenBy writtenBy) {
	}

	/** period 가 비어 있으면 관리사무소가 아직 이번 달 회차를 만들지 않은 것이다 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	record StatusResponse(String yearMonth, Instant deadlineAt, Period.Phase phase, Instant loadedAt,
			int meterDigits, List<UnitDto> units) {

		static StatusResponse empty(String yearMonth) {
			return new StatusResponse(yearMonth, null, null, Instant.now(), 0, List.of());
		}

		static StatusResponse from(MonthStatus s) {
			return new StatusResponse(s.period().label(), s.period().deadlineAt(), s.phase(), s.loadedAt(),
					s.settings().digits(),
					s.units()
						.stream()
						.map(u -> new UnitDto(u.building(), u.unitNo(), u.floor(), u.value(), u.submittedAt(),
								u.writtenBy()))
						.toList());
		}
	}

	private final MonthStatusService service;

	GuardStatusController(MonthStatusService service) {
		this.service = service;
	}

	@GetMapping("/api/guard/status")
	StatusResponse status() {
		var month = service.thisMonth();
		return service.status(month)
			.map(StatusResponse::from)
			.orElseGet(() -> StatusResponse.empty(java.time.YearMonth.from(month).toString()));
	}
}

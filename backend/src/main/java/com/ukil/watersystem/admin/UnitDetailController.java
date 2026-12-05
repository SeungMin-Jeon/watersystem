package com.ukil.watersystem.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ukil.watersystem.auth.AccountPrincipal;
import com.ukil.watersystem.reading.Period;
import com.ukil.watersystem.reading.WrittenBy;
import com.ukil.watersystem.admin.UnitDetailService.Detail;
import com.ukil.watersystem.admin.UnitDetailService.ErrorCode;
import com.ukil.watersystem.admin.UnitDetailService.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 관리자 세대 상세 API (P7). 관리자만 부를 수 있다 (SecurityConfig).
 * - GET  /api/admin/units/{unitId} : 이 집의 달마다 기록(최근 달부터)과 변경 이력
 * - PUT  /api/admin/units/{unitId}/readings/{yearMonth} : 대신 적기(기록 없음) 또는 고치기(기록 있음, 사유 필수)
 * - POST /api/admin/units/{unitId}/readings/{yearMonth}/review : "확인 필요"를 확인 완료로
 * 성공하면 바뀐 상세를, 실패하면 400/409 와 이유 코드를 준다. 세대·회차가 없으면 404.
 */
@RestController
@RequestMapping("/api/admin/units/{unitId}")
class UnitDetailController {

	record WriteRequest(@NotNull BigDecimal value, @Size(max = 200) String reason) {
	}

	record ErrorResponse(ErrorCode code) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	record MonthDto(String yearMonth, Period.Phase phase, BigDecimal value, BigDecimal usage, WrittenBy writtenBy,
			Instant submittedAt, Instant updatedAt, String reviewStatus, String reviewReason) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	record HistoryDto(Instant at, String action, String actorRole, String actorLoginId, String yearMonth,
			BigDecimal beforeValue, BigDecimal afterValue, String reason) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	record DetailResponse(long unitId, String building, String unitNo, String residentLoginId, String unitLabel,
			int meterDigits, List<MonthDto> months, List<HistoryDto> history) {

		static DetailResponse from(Detail d) {
			return new DetailResponse(d.unit().id(), d.unit().building(), d.unit().unitNo(),
					d.unit().residentLoginId(), d.settings().unitLabel(), d.settings().digits(),
					d.months()
						.stream()
						.map(m -> new MonthDto(m.period().label(), m.phase(), m.value(), m.usage(), m.writtenBy(),
								m.submittedAt(), m.updatedAt(), m.reviewStatus(), m.reviewReason()))
						.toList(),
					d.history()
						.stream()
						.map(h -> new HistoryDto(h.at(), h.action(), h.actorRole(), h.actorLoginId(), h.period(),
								h.beforeValue(), h.afterValue(), h.reason()))
						.toList());
		}
	}

	private final UnitDetailService service;

	UnitDetailController(UnitDetailService service) {
		this.service = service;
	}

	@GetMapping
	DetailResponse detail(@PathVariable long unitId) {
		return service.detail(unitId).map(DetailResponse::from).orElseThrow(UnitDetailController::notFound);
	}

	@PutMapping("/readings/{yearMonth}")
	ResponseEntity<?> write(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable long unitId,
			@PathVariable String yearMonth, @Valid @RequestBody WriteRequest body) {
		return respond(service.write(unitId, parse(yearMonth), body.value(), body.reason(), principal.getAccountId()));
	}

	@PostMapping("/readings/{yearMonth}/review")
	ResponseEntity<?> resolve(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable long unitId,
			@PathVariable String yearMonth) {
		return respond(service.resolve(unitId, parse(yearMonth), principal.getAccountId()));
	}

	private static ResponseEntity<?> respond(Optional<Result> result) {
		Result r = result.orElseThrow(UnitDetailController::notFound);
		return r.error()
			.<ResponseEntity<?>>map(code -> ResponseEntity
				.status(code == ErrorCode.NOTHING_TO_REVIEW ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST)
				.body(new ErrorResponse(code)))
			.orElseGet(() -> ResponseEntity.ok(DetailResponse.from(r.detail().orElseThrow())));
	}

	private static LocalDate parse(String yearMonth) {
		try {
			return YearMonth.parse(yearMonth).atDay(1);
		}
		catch (DateTimeParseException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "yearMonth 는 2026-11 모양");
		}
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

}

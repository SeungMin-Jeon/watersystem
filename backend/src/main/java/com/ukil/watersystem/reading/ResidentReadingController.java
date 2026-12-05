package com.ukil.watersystem.reading;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ukil.watersystem.auth.AccountPrincipal;
import com.ukil.watersystem.reading.ResidentReadingService.ErrorCode;
import com.ukil.watersystem.reading.ResidentReadingService.View;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 입주민 검침값 API (P3). 입주민 계정만 부를 수 있다 (SecurityConfig).
 * - GET /api/resident/reading : 이번 달 상황 (회차, 낸 값, 지난달 값)
 * - PUT /api/resident/reading : 이번 달 값을 적거나 고친다. 성공하면 바뀐 상황을, 실패하면 400/409 와 이유 코드
 * - GET /api/resident/reading/history?year=2026 : 한 해의 달마다 기록 (P4). year 가 없으면 올해
 *
 * 같은 요청을 여러 번 보내도 결과가 같으므로(이번 달 값 = 이 값) PUT 이다.
 */
@RestController
@RequestMapping("/api/resident/reading")
class ResidentReadingController {

	record SubmitRequest(@NotNull BigDecimal value) {
	}

	record ErrorResponse(ErrorCode code) {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	/** penaltyDate·penaltyAmount: 안 내면 언제 얼마가 더해져 자동으로 적히는지. 부과를 쓰지 않으면 비어 있다 */
	record PeriodDto(String yearMonth, Instant opensAt, Instant deadlineAt, LocalDate penaltyDate,
			Integer penaltyAmount, Period.Phase phase) {
	}

	record ReadingDto(BigDecimal value, WrittenBy writtenBy, Instant submittedAt, Instant updatedAt,
			boolean needsReview) {
	}

	record PreviousDto(String yearMonth, BigDecimal value) {
	}

	/** period 가 비어 있으면 관리사무소가 아직 이번 달 회차를 만들지 않은 것이다 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	record ViewResponse(String buildingName, String unitNo, String unitLabel, int meterDigits, PeriodDto period,
			ReadingDto reading, PreviousDto previous, boolean canWrite) {

		static ViewResponse from(View v) {
			MeterSettings s = v.settings();
			return new ViewResponse(v.buildingName(), v.unitNo(), s.unitLabel(), s.digits(),
					v.period()
						.map(p -> new PeriodDto(p.label(), p.opensAt(), p.deadlineAt(), v.penaltyDate(),
								s.penaltyAmount(), v.phase()))
						.orElse(null),
					v.reading()
						.map(r -> new ReadingDto(s.display(r.value()), r.writtenBy(), r.submittedAt(), r.updatedAt(),
								"NEEDS_REVIEW".equals(r.reviewStatus())))
						.orElse(null),
					v.previous()
						.map(p -> new PreviousDto(java.time.YearMonth.from(p.yearMonth()).toString(),
								s.display(p.value())))
						.orElse(null),
					v.canWrite());
		}
	}

	record MonthDto(String yearMonth, BigDecimal value, BigDecimal usage, WrittenBy writtenBy, boolean needsReview) {
	}

	/** firstYear ~ thisYear 사이만 볼 수 있다. 화면은 이 범위로 "작년 보기"를 보여 줄지 정한다 */
	@JsonInclude(JsonInclude.Include.ALWAYS)
	record HistoryResponse(String buildingName, String unitNo, String unitLabel, int meterDigits, int year,
			int firstYear, int thisYear, java.util.List<MonthDto> months) {
	}

	private final ResidentReadingService service;
	private final ResidentHistoryService historyService;

	ResidentReadingController(ResidentReadingService service, ResidentHistoryService historyService) {
		this.service = service;
		this.historyService = historyService;
	}

	@GetMapping("/history")
	HistoryResponse history(@AuthenticationPrincipal AccountPrincipal principal,
			@RequestParam(required = false) Integer year) {
		var h = historyService.history(principal.getAccountId(), year);
		return new HistoryResponse(h.buildingName(), h.unitNo(), h.settings().unitLabel(), h.settings().digits(),
				h.year(), h.firstYear(), h.thisYear(),
				h.months()
					.stream()
					.map(m -> new MonthDto(java.time.YearMonth.from(m.yearMonth()).toString(), m.value(), m.usage(),
							m.writtenBy(), m.needsReview()))
					.toList());
	}

	@GetMapping
	ViewResponse view(@AuthenticationPrincipal AccountPrincipal principal) {
		return ViewResponse.from(service.view(principal.getAccountId()));
	}

	@PutMapping
	ResponseEntity<?> submit(@AuthenticationPrincipal AccountPrincipal principal,
			@Valid @RequestBody SubmitRequest body) {
		return service.submit(principal.getAccountId(), body.value())
			.<ResponseEntity<?>>map(code -> ResponseEntity
				.status(code == ErrorCode.INVALID_VALUE ? HttpStatus.BAD_REQUEST : HttpStatus.CONFLICT)
				.body(new ErrorResponse(code)))
			.orElseGet(() -> ResponseEntity.ok(ViewResponse.from(service.view(principal.getAccountId()))));
	}
}

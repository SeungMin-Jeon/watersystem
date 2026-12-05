package com.ukil.watersystem.reading;

import com.ukil.watersystem.account.Role;
import com.ukil.watersystem.audit.AuditLog;
import com.ukil.watersystem.audit.AuditLog.Action;
import com.ukil.watersystem.audit.AuditLog.ReadingSnapshot;
import com.ukil.watersystem.config.TimeConfig;
import com.ukil.watersystem.reading.ReadingStore.Previous;
import com.ukil.watersystem.reading.ReadingStore.Reading;
import com.ukil.watersystem.reading.ReadingStore.Review;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 입주민의 이번 달 검침값 (P3, D-014·D-031). 입주민은 자기 집의 이번 달 값만 보고 적는다.
 *
 * 규칙
 * - 적는 기간(시작 ~ 기한) 안에만 적거나 고칠 수 있다. 기한이 지나면 관리사무소만 고친다.
 * - 관리사무소가 대신 적었거나 고친 값은 입주민이 바꾸지 않는다 (D-031). 확인을 거친 값을 모르고 덮어쓰지 않게 한다.
 * - 지난달보다 작아도 받는다. "확인 필요"로 표시만 한다 (D-012).
 * - 적거나 고칠 때마다 변경 이력을 남긴다 (D-010).
 */
@Service
public class ResidentReadingService {

	/** 입주민이 볼 이번 달 상황 */
	public record View(String buildingName, String unitNo, MeterSettings settings, Optional<Period> period,
			Period.Phase phase, Optional<Reading> reading, Optional<Previous> previous, LocalDate penaltyDate) {

		/** 입주민이 지금 적거나 고칠 수 있는지 */
		public boolean canWrite() {
			return phase == Period.Phase.OPEN && reading.map(r -> r.writtenBy() == WrittenBy.RESIDENT).orElse(true);
		}
	}

	/** 적지 못한 이유. 화면 문구는 texts.ts 가 정한다 (D-017) */
	public enum ErrorCode {
		/** 계량기에 적힐 수 없는 값 (자릿수를 넘거나 음수, 소수) */
		INVALID_VALUE,
		/** 적는 기간이 아님 (시작 전, 기한 지남, 이번 달 회차가 없음) */
		NOT_OPEN,
		/** 관리사무소가 적었거나 고친 값이라 입주민이 바꿀 수 없음 */
		ENTERED_BY_OFFICE
	}

	private record UnitRef(long id, String buildingName, String unitNo) {
	}

	private final JdbcClient jdbc;
	private final ReadingStore store;
	private final AuditLog auditLog;
	private final Clock clock;

	ResidentReadingService(JdbcClient jdbc, ReadingStore store, AuditLog auditLog, Clock clock) {
		this.jdbc = jdbc;
		this.store = store;
		this.auditLog = auditLog;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public View view(long accountId) {
		return view(unitOf(accountId), false);
	}

	/**
	 * 이번 달 값을 적거나 고친다. 성공하면 비어 있는 값을, 실패하면 이유를 돌려준다.
	 *
	 * 트랜잭션 하나로 묶는다: 값 저장과 변경 이력이 함께 들어가거나 함께 취소된다.
	 * 세대 줄을 먼저 잠가, 같은 집에서 동시에 두 번 보내도 하나씩 차례로 처리한다.
	 */
	@Transactional
	public Optional<ErrorCode> submit(long accountId, BigDecimal value) {
		UnitRef unit = unitOf(accountId);
		store.lockUnit(unit.id());
		View view = view(unit, true);
		if (!view.settings().fits(value)) {
			return Optional.of(ErrorCode.INVALID_VALUE);
		}
		if (view.phase() != Period.Phase.OPEN) {
			return Optional.of(ErrorCode.NOT_OPEN);
		}
		if (!view.canWrite()) {
			return Optional.of(ErrorCode.ENTERED_BY_OFFICE);
		}

		Period period = view.period().orElseThrow();
		Review review = Review.compare(value, view.previous());
		ReadingSnapshot after = new ReadingSnapshot(period.label(), value, "RESIDENT");
		Optional<Reading> existing = view.reading();
		if (existing.isEmpty()) {
			store.insert(unit.id(), period.id(), value, "RESIDENT", accountId, review);
			auditLog.reading(accountId, Role.RESIDENT, Action.READING_CREATE, unit.id(), null, after, null);
		}
		else if (existing.get().value().compareTo(value) != 0) {
			Reading before = existing.get();
			store.update(before.id(), value, "RESIDENT", accountId, review);
			auditLog.reading(accountId, Role.RESIDENT, Action.READING_UPDATE, unit.id(),
					new ReadingSnapshot(period.label(), view.settings().display(before.value()), before.source()), after, null);
		}
		// 같은 값을 다시 내면 아무것도 바꾸지 않는다 (이력도 남기지 않음)
		return Optional.empty();
	}

	private View view(UnitRef unit, boolean lock) {
		MeterSettings settings = store.settings();
		Instant now = clock.instant();
		LocalDate thisMonth = YearMonth.now(clock.withZone(TimeConfig.ZONE)).atDay(1);
		Optional<Period> period = store.period(thisMonth);
		Period.Phase phase = period.map(p -> p.phaseAt(now)).orElse(Period.Phase.BEFORE_OPEN);
		Optional<Reading> reading = period.flatMap(p -> store.reading(unit.id(), p.id(), lock));
		Optional<Previous> previous = store.previous(unit.id(), thisMonth);
		LocalDate penaltyDate = period.map(p -> settings.penaltyDate(p.deadlineDate(TimeConfig.ZONE))).orElse(null);
		return new View(unit.buildingName(), unit.unitNo(), settings, period, phase, reading, previous, penaltyDate);
	}

	private UnitRef unitOf(long accountId) {
		return jdbc.sql("""
				SELECT u.id, u.building_name, u.unit_no
				  FROM account a JOIN unit u ON u.id = a.unit_id
				 WHERE a.id = :id
				""")
			.param("id", accountId)
			.query((rs, i) -> new UnitRef(rs.getLong(1), rs.getString(2), rs.getString(3)))
			.single();
	}
}

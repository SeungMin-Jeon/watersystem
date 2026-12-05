package com.ukil.watersystem.audit;

import com.ukil.watersystem.account.Role;
import java.math.BigDecimal;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 변경 이력(audit_log)에 한 줄을 더한다 (D-010). 고치거나 지우지 않고 더하기만 한다.
 *
 * 검침값 이력의 이전·이후 값은 {"period": "2026-12", "value": 1234, "source": "RESIDENT"} 모양의 JSON 이다 (D-031).
 * 이력을 남기는 쪽과 같은 트랜잭션에서 부른다. 값은 바뀌었는데 이력만 빠지는 일이 없게 하려는 것이다.
 */
@Component
public class AuditLog {

	/** 무엇을 했는지 (docs/data-model.md audit_log.action) */
	public enum Action {
		/** 입주민이 이번 달 값을 처음 적음 */
		READING_CREATE,
		/** 이미 있는 값을 고침 (입주민은 기한 안, 관리자는 언제든) */
		READING_UPDATE,
		/** 관리자가 대신 적음 */
		PROXY_ENTRY,
		/** 관리자가 "확인 필요"를 확인함 */
		READING_REVIEW,
		/** 관리자가 비밀번호를 새로 만들어 줌 */
		PASSWORD_RESET,
		/** 관리자가 잠금을 풂 */
		ACCOUNT_UNLOCK
	}

	/** 검침값 한 건의 모습. 이력의 이전·이후 값에 쓴다 */
	public record ReadingSnapshot(String period, BigDecimal value, String source) {
	}

	private final JdbcClient jdbc;

	AuditLog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** 검침값의 변경. before 는 처음 적을 때 비어 있다 */
	public void reading(long actorAccountId, Role actorRole, Action action, long unitId, ReadingSnapshot before,
			ReadingSnapshot after, String reason) {
		jdbc.sql("""
				INSERT INTO audit_log (actor_account_id, actor_role, action, target_unit_id, before_value, after_value, reason)
				VALUES (:actor, :role, :action, :unitId,
				        CASE WHEN :beforePeriod::text IS NULL THEN NULL
				             ELSE jsonb_build_object('period', :beforePeriod::text, 'value', :beforeValue::numeric,
				                                     'source', :beforeSource::text) END,
				        CASE WHEN :afterPeriod::text IS NULL THEN NULL
				             ELSE jsonb_build_object('period', :afterPeriod::text, 'value', :afterValue::numeric,
				                                     'source', :afterSource::text) END,
				        :reason)
				""")
			.param("actor", actorAccountId)
			.param("role", actorRole.name())
			.param("action", action.name())
			.param("unitId", unitId)
			.param("beforePeriod", before == null ? null : before.period())
			.param("beforeValue", before == null ? null : before.value())
			.param("beforeSource", before == null ? null : before.source())
			.param("afterPeriod", after == null ? null : after.period())
			.param("afterValue", after == null ? null : after.value())
			.param("afterSource", after == null ? null : after.source())
			.param("reason", reason)
			.update();
	}

	/** 계정 관리(비밀번호 새로 만들기, 잠금 풀기). 비밀번호 값은 남기지 않는다 */
	public void account(long actorAccountId, Role actorRole, Action action, Long targetUnitId, String targetLoginId) {
		jdbc.sql("""
				INSERT INTO audit_log (actor_account_id, actor_role, action, target_unit_id, after_value)
				VALUES (:actor, :role, :action, :unitId, jsonb_build_object('loginId', :loginId::text))
				""")
			.param("actor", actorAccountId)
			.param("role", actorRole.name())
			.param("action", action.name())
			.param("unitId", targetUnitId)
			.param("loginId", targetLoginId)
			.update();
	}
}

-- 변경 이력 (추가만 가능). docs/data-model.md 의 audit_log.
-- 관리자의 수정·대리 입력·비밀번호 재설정은 모두 여기에 남긴다 (D-010).
CREATE TABLE audit_log (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    actor_account_id  BIGINT      REFERENCES account (id),  -- 시스템(스케줄러)이면 비어 있음
    actor_role        VARCHAR(20) NOT NULL,
    action            VARCHAR(40) NOT NULL,
    target_unit_id    BIGINT      REFERENCES unit (id),
    before_value      JSONB,
    after_value       JSONB,
    reason            TEXT,
    CONSTRAINT ck_audit_log_actor_role CHECK (actor_role IN ('RESIDENT', 'GUARD', 'ADMIN', 'SYSTEM')),
    -- 행위자가 계정이면 SYSTEM 일 수 없고, 계정이 없으면 SYSTEM 이어야 한다
    CONSTRAINT ck_audit_log_actor CHECK ((actor_account_id IS NULL) = (actor_role = 'SYSTEM'))
);

CREATE INDEX ix_audit_log_target_unit ON audit_log (target_unit_id, created_at);
CREATE INDEX ix_audit_log_created_at ON audit_log (created_at);

-- 수정·삭제 금지. 앱이 테이블 소유자로 접속해도 막히도록 권한 대신 트리거로 지킨다.
CREATE FUNCTION audit_log_forbid_change() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_log 는 추가만 할 수 있습니다 (% 불가)', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_log_no_update_delete
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_forbid_change();

CREATE TRIGGER trg_audit_log_no_truncate
    BEFORE TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION audit_log_forbid_change();

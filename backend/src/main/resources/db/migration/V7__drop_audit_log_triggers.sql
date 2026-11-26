-- audit_log 의 수정·삭제 차단 트리거를 제거한다 (V6 에서 만든 것).
-- 변경 이력을 지우거나 고치지 않는다는 원칙은 유지하되, 이 방식(트리거)은 쓰지 않기로 했다.
DROP TRIGGER trg_audit_log_no_update_delete ON audit_log;
DROP TRIGGER trg_audit_log_no_truncate ON audit_log;
DROP FUNCTION audit_log_forbid_change();

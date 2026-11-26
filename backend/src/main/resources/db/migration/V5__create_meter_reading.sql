-- 검침 기록 (핵심). docs/data-model.md 의 meter_reading.
-- 값은 게이지에 보이는 숫자 그대로 저장한다 (D-013). 사용량은 저장하지 않고 (이번 값 - 이전 값)으로 계산한다.
-- 이전 값보다 작아도 거절하지 않고 "확인 필요"로 표시한다 (D-012).
CREATE TABLE meter_reading (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    unit_id        BIGINT        NOT NULL REFERENCES unit (id),
    period_id      BIGINT        NOT NULL REFERENCES reading_period (id),
    value          NUMERIC(12,3) NOT NULL CHECK (value >= 0),
    source         VARCHAR(20)   NOT NULL,
    created_by     BIGINT        REFERENCES account (id),  -- 자동 부과(PENALTY)는 비어 있음
    updated_by     BIGINT        REFERENCES account (id),
    submitted_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    review_status  VARCHAR(20)   NOT NULL DEFAULT 'NONE',
    review_reason  VARCHAR(20),
    reviewed_by    BIGINT        REFERENCES account (id),
    reviewed_at    TIMESTAMPTZ,
    -- 세대당 월 1건. 부과 배치가 두 번 돌아도 중복되지 않게 하는 근거다.
    CONSTRAINT uq_meter_reading_unit_period UNIQUE (unit_id, period_id),
    CONSTRAINT ck_meter_reading_source
        CHECK (source IN ('RESIDENT', 'ADMIN_PROXY', 'PENALTY', 'BASELINE')),
    CONSTRAINT ck_meter_reading_review_status
        CHECK (review_status IN ('NONE', 'NEEDS_REVIEW', 'RESOLVED')),
    CONSTRAINT ck_meter_reading_review_reason
        CHECK (review_reason IN ('DECREASED', 'LARGE_JUMP', 'ROLLOVER')),
    -- 정상(NONE)이면 사유가 없고, 확인 필요·확인 완료면 사유가 있다
    CONSTRAINT ck_meter_reading_status_reason
        CHECK ((review_status = 'NONE') = (review_reason IS NULL))
);

-- "이번 회차에 기록이 없는 세대" 조회와 회차별 목록용 (unit_id 쪽은 유일 제약의 인덱스가 맡는다)
CREATE INDEX ix_meter_reading_period_id ON meter_reading (period_id);
-- 관리자 "확인 필요 목록"용
CREATE INDEX ix_meter_reading_needs_review ON meter_reading (period_id) WHERE review_status = 'NEEDS_REVIEW';

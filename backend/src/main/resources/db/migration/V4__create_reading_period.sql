-- 검침 회차 (월 1행). docs/data-model.md 의 reading_period.
-- year_month 는 해당 월의 1일 날짜로 저장한다 (예: 2026-12-01). 연도가 바뀌어도 정렬·비교가 정확하다.
CREATE TABLE reading_period (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    year_month          DATE        NOT NULL,
    opens_at            TIMESTAMPTZ NOT NULL,
    deadline_at         TIMESTAMPTZ NOT NULL,
    penalty_applied_at  TIMESTAMPTZ,
    CONSTRAINT uq_reading_period_year_month UNIQUE (year_month),
    CONSTRAINT ck_reading_period_first_day CHECK (EXTRACT(DAY FROM year_month) = 1),
    CONSTRAINT ck_reading_period_deadline CHECK (deadline_at > opens_at)
);

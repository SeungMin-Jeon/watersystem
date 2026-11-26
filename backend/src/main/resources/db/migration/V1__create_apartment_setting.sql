-- 아파트별 설정 (항상 1행). docs/data-model.md 의 apartment_setting.
-- 아직 정해지지 않은 값(기한, 가산량, 부과 시점, 로그인 유지 기간)은 비워 두고 관리자가 설정한다.
CREATE TABLE apartment_setting (
    id                       SMALLINT PRIMARY KEY CHECK (id = 1),
    apartment_name           VARCHAR(100) NOT NULL,
    meter_unit_label         VARCHAR(10)  NOT NULL,
    meter_digits             SMALLINT     NOT NULL CHECK (meter_digits BETWEEN 1 AND 9),
    meter_decimal_places     SMALLINT     NOT NULL CHECK (meter_decimal_places BETWEEN 0 AND 3),
    submission_open_day      SMALLINT     CHECK (submission_open_day BETWEEN 1 AND 31),
    submission_deadline_day  SMALLINT     CHECK (submission_deadline_day BETWEEN 1 AND 31),
    penalty_enabled          BOOLEAN      NOT NULL DEFAULT FALSE,
    penalty_amount           INTEGER      CHECK (penalty_amount >= 0),
    penalty_after_days       SMALLINT     CHECK (penalty_after_days >= 0),
    penalty_accumulate       BOOLEAN      NOT NULL DEFAULT TRUE,
    login_keep_days          SMALLINT     CHECK (login_keep_days >= 0),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 확정된 사실만 넣는다: 아파트 이름, 단위 m³, 4자리, 소수점 없음, 연속 미작성은 누적 (D-005, D-013, D-015)
INSERT INTO apartment_setting (id, apartment_name, meter_unit_label, meter_digits, meter_decimal_places, penalty_accumulate)
VALUES (1, '욱일아파트', 'm³', 4, 0, TRUE);

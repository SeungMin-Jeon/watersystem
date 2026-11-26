-- 세대 (468행). docs/data-model.md 의 unit.
-- 동 테이블은 따로 두지 않고 동 이름을 문자열로 둔다. 호수는 `501` 형식의 문자열 (D-013).
CREATE TABLE unit (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    building_name  VARCHAR(20) NOT NULL,
    unit_no        VARCHAR(10) NOT NULL,
    CONSTRAINT uq_unit_building_unit_no UNIQUE (building_name, unit_no)
);

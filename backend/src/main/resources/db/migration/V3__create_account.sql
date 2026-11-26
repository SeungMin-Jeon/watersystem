-- 계정. docs/data-model.md 의 account.
-- 입주민 계정은 사람이 아닌 세대에 붙는다 (D-010). 세대당 입주민 계정은 1개.
CREATE TABLE account (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login_id              VARCHAR(50)  NOT NULL,
    password_hash         VARCHAR(100) NOT NULL,
    role                  VARCHAR(20)  NOT NULL,
    unit_id               BIGINT       REFERENCES unit (id),
    display_name          VARCHAR(50),
    enabled               BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password  BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_login_count    INTEGER      NOT NULL DEFAULT 0 CHECK (failed_login_count >= 0),
    locked_until          TIMESTAMPTZ,
    last_login_at         TIMESTAMPTZ,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_account_login_id UNIQUE (login_id),
    -- 세대당 입주민 계정 1개 (unit_id 가 NULL 인 경비원·관리자는 여러 명이어도 된다)
    CONSTRAINT uq_account_unit_id UNIQUE (unit_id),
    CONSTRAINT ck_account_role CHECK (role IN ('RESIDENT', 'GUARD', 'ADMIN')),
    -- 입주민만 세대를 가진다
    CONSTRAINT ck_account_role_unit CHECK ((role = 'RESIDENT') = (unit_id IS NOT NULL))
);

-- V1 의 설정 테이블에 변경자 추적을 연결한다 (account 가 이제 존재한다).
ALTER TABLE apartment_setting
    ADD COLUMN updated_by BIGINT REFERENCES account (id);

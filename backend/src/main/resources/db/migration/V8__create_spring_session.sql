-- 로그인 세션 저장소 (D-018). Spring Session JDBC 가 읽고 쓰는 테이블이다.
-- 구조는 spring-session-jdbc 4.2.0 에 들어 있는 schema-postgresql.sql 과 같다. 라이브러리가 직접 만들지 않게 하고
-- (spring.session.jdbc.initialize-schema=never) 다른 테이블처럼 Flyway 로만 만든다.
-- 현재 로그인 중인 사람만 담는다. 만료된 세션은 Spring Session 이 주기적으로 지우며, 이력은 audit_log 가 맡는다.

-- 세션 1개 = 1행. 시간 값은 1970-01-01 부터의 밀리초다.
CREATE TABLE spring_session (
    primary_id             CHAR(36)     NOT NULL,
    session_id             CHAR(36)     NOT NULL,  -- 쿠키에 담기는 값
    creation_time          BIGINT       NOT NULL,
    last_access_time       BIGINT       NOT NULL,  -- 마지막으로 사용한 때
    max_inactive_interval  INT          NOT NULL,  -- 사용하지 않고 버티는 시간(초). login_keep_days 에서 온다
    expiry_time            BIGINT       NOT NULL,  -- last_access_time + max_inactive_interval
    principal_name         VARCHAR(100),           -- 로그인한 아이디 (account.login_id)
    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
);

CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);     -- 만료 세션 정리용
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);  -- 한 계정의 로그인을 모두 끊을 때 (비밀번호 재설정, 정지)

-- 세션에 붙는 값(로그인 정보, CSRF 토큰 등). 세션이 지워지면 함께 지워진다.
CREATE TABLE spring_session_attributes (
    session_primary_id  CHAR(36)      NOT NULL,
    attribute_name      VARCHAR(200)  NOT NULL,
    attribute_bytes     BYTEA         NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);

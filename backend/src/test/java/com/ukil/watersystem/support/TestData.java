package com.ukil.watersystem.support;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 테스트용 가짜 데이터를 넣고 지우는 도우미. 실제 입주민 정보는 쓰지 않는다.
 * 모든 테스트가 같은 DB 를 함께 쓰므로, 테스트가 끝나면 cleanUp() 으로 넣은 것을 모두 지운다.
 */
public final class TestData {

	public static final String PASSWORD = "test-pass-1234";

	private final JdbcClient jdbc;
	private final String hash;

	public TestData(JdbcClient jdbc, PasswordEncoder passwordEncoder) {
		this.jdbc = jdbc;
		this.hash = passwordEncoder.encode(PASSWORD);
	}

	/** 세대와 입주민 계정. 돌려주는 값은 세대 id */
	public long resident(String loginId, String building, String unitNo) {
		long unitId = unit(building, unitNo);
		jdbc.sql("INSERT INTO account (login_id, password_hash, role, unit_id) VALUES (?, ?, 'RESIDENT', ?)")
			.params(loginId, hash, unitId)
			.update();
		return unitId;
	}

	/** 계정 없는 세대 */
	public long unit(String building, String unitNo) {
		return jdbc.sql("INSERT INTO unit (building_name, unit_no) VALUES (?, ?) RETURNING id")
			.params(building, unitNo)
			.query(Long.class)
			.single();
	}

	/** 경비원·관리자 계정. 돌려주는 값은 계정 id */
	public long staff(String loginId, String role) {
		return jdbc.sql("INSERT INTO account (login_id, password_hash, role) VALUES (?, ?, ?) RETURNING id")
			.params(loginId, hash, role)
			.query(Long.class)
			.single();
	}

	public long accountId(String loginId) {
		return jdbc.sql("SELECT id FROM account WHERE login_id = ?").param(loginId).query(Long.class).single();
	}

	/** 회차. yearMonth 는 그달 1일 */
	public long period(LocalDate yearMonth, Instant opensAt, Instant deadlineAt) {
		return jdbc.sql("""
				INSERT INTO reading_period (year_month, opens_at, deadline_at) VALUES (?, ?, ?) RETURNING id
				""")
			.params(yearMonth, utc(opensAt), utc(deadlineAt))
			.query(Long.class)
			.single();
	}

	/** 검침 기록. by 는 적은 계정(자동 부과면 null) */
	public long reading(long unitId, long periodId, int value, String source, Long by) {
		return jdbc.sql("""
				INSERT INTO meter_reading (unit_id, period_id, value, source, created_by, updated_by)
				VALUES (?, ?, ?, ?, ?, ?) RETURNING id
				""")
			.params(unitId, periodId, value, source, by, by)
			.query(Long.class)
			.single();
	}

	public void cleanUp() {
		jdbc.sql("DELETE FROM audit_log").update();
		jdbc.sql("DELETE FROM meter_reading").update();
		jdbc.sql("DELETE FROM reading_period").update();
		jdbc.sql("DELETE FROM spring_session").update();
		jdbc.sql("DELETE FROM account").update();
		jdbc.sql("DELETE FROM unit").update();
	}

	private static OffsetDateTime utc(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}
}

package com.ukil.watersystem.dev;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개발용 가짜 계정. dev 프로필에서만 실행되며 운영에서는 이 클래스가 아예 동작하지 않는다.
 * 서버가 시작할 때 없는 계정만 만든다. 이미 있으면 건드리지 않는다(비밀번호를 바꿔 시험한 결과가 유지된다).
 * 실제 입주민 정보가 아닌 가짜 데이터다.
 */
@Component
@Profile({ "dev", "demo" })
@Order(1) // 468세대 가짜 데이터(DevFakeData)보다 먼저: 시험용 계정의 설정(da301 비밀번호 변경 필요)이 먼저 자리 잡게
class DevFakeAccounts implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DevFakeAccounts.class);

	private final JdbcClient jdbc;
	private final PasswordEncoder passwordEncoder;
	private final String fakePassword;

	DevFakeAccounts(JdbcClient jdbc, PasswordEncoder passwordEncoder,
			@Value("${dev.fake-password}") String fakePassword) {
		this.jdbc = jdbc;
		this.passwordEncoder = passwordEncoder;
		this.fakePassword = fakePassword;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		// 해시는 일부러 느리게 만든 계산이라 한 번만 만들어 같이 쓴다
		String hash = passwordEncoder.encode(fakePassword);

		resident("ga501", "가", "501", false, hash);
		resident("na201", "나", "201", false, hash);
		// 첫 로그인 비밀번호 변경 흐름을 시험하는 계정
		resident("da301", "다", "301", true, hash);
		staff("guard1", "GUARD", "경비원(가짜)", hash);
		staff("admin1", "ADMIN", "관리자(가짜)", hash);

		log.info("개발용 가짜 계정 준비됨: ga501, na201, da301(비밀번호 변경 필요), guard1, admin1. 비밀번호는 application-dev.properties 의 dev.fake-password");
	}

	private void resident(String loginId, String building, String unitNo, boolean mustChangePassword, String hash) {
		jdbc.sql("""
				INSERT INTO unit (building_name, unit_no) VALUES (:building, :unitNo)
				ON CONFLICT (building_name, unit_no) DO NOTHING
				""").param("building", building).param("unitNo", unitNo).update();
		jdbc.sql("""
				INSERT INTO account (login_id, password_hash, role, unit_id, must_change_password)
				SELECT :loginId, :hash, 'RESIDENT', u.id, :mustChange
				  FROM unit u
				 WHERE u.building_name = :building AND u.unit_no = :unitNo
				ON CONFLICT (login_id) DO NOTHING
				""")
			.param("loginId", loginId)
			.param("hash", hash)
			.param("mustChange", mustChangePassword)
			.param("building", building)
			.param("unitNo", unitNo)
			.update();
	}

	private void staff(String loginId, String role, String displayName, String hash) {
		jdbc.sql("""
				INSERT INTO account (login_id, password_hash, role, display_name)
				VALUES (:loginId, :hash, :role, :displayName)
				ON CONFLICT (login_id) DO NOTHING
				""")
			.param("loginId", loginId)
			.param("hash", hash)
			.param("role", role)
			.param("displayName", displayName)
			.update();
	}
}

package com.ukil.watersystem.dev;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 데모용 가짜 데이터 (D-027, D-029). dev 프로필에서만 실행되며 운영에서는 이 클래스가 아예 동작하지 않는다.
 * 운영 DB 에 들어가면 안 되므로 Flyway 마이그레이션이 아니라 이 코드로 만든다.
 *
 * 1. 468세대: 모든 동 6층, 가·나·다는 층마다 12호, 라·마·바는 층마다 14호 (101 ~ 612 / 614)
 * 2. 세대마다 입주민 계정: 동 영문 표기 + 호수 (ga501, D-019)
 *
 * DevFakeAccounts(ga501·na201·da301·guard1·admin1)가 먼저 돈 뒤에 실행된다(@Order).
 * 이미 있는 세대·계정은 건너뛰므로 서버를 여러 번 켜도 중복되지 않고, 시험용 계정의 설정(비밀번호 변경 필요 등)도 그대로다.
 * 실제 입주민 정보가 아닌 가짜 데이터다.
 */
@Component
@Profile({ "dev", "demo" })
@Order(2)
class DevFakeData implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DevFakeData.class);

	/** 동 이름, 아이디 앞부분(D-019), 층마다 호 수. 모든 동 6층 (D-029) */
	record Building(String name, String loginIdPrefix, int unitsPerFloor) {
	}

	static final int FLOORS = 6;

	static final List<Building> BUILDINGS = List.of(
			new Building("가", "ga", 12),
			new Building("나", "na", 12),
			new Building("다", "da", 12),
			new Building("라", "ra", 14),
			new Building("마", "ma", 14),
			new Building("바", "ba", 14));

	private final JdbcTemplate jdbc;
	private final PasswordEncoder passwordEncoder;
	private final String fakePassword;

	DevFakeData(JdbcTemplate jdbc, PasswordEncoder passwordEncoder,
			@Value("${dev.fake-password}") String fakePassword) {
		this.jdbc = jdbc;
		this.passwordEncoder = passwordEncoder;
		this.fakePassword = fakePassword;
	}

	/** 한 트랜잭션: 중간에 실패하면 이번에 넣은 것을 모두 되돌려 어중간한 상태가 남지 않는다. */
	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		int newUnits = createUnits();
		int newAccounts = createResidentAccounts();
		log.info("가짜 세대·입주민 계정 준비됨: 새로 만든 세대 {}개, 새로 만든 계정 {}개 (이미 있던 것은 건너뜀)", newUnits, newAccounts);
	}

	/** 호수: 층 + 두 자리 호 번호. 1층 1호 → 101, 6층 14호 → 614 */
	static String unitNo(int floor, int line) {
		return floor + String.format("%02d", line);
	}

	/** 세대 468개. 묶어서(batch) 한 번에 보낸다. 이미 있는 세대는 DB 가 건너뛴다(ON CONFLICT DO NOTHING). */
	private int createUnits() {
		List<Object[]> rows = new ArrayList<>();
		for (Building b : BUILDINGS) {
			for (int floor = 1; floor <= FLOORS; floor++) {
				for (int line = 1; line <= b.unitsPerFloor(); line++) {
					rows.add(new Object[] { b.name(), unitNo(floor, line) });
				}
			}
		}
		return countInserted(jdbc.batchUpdate("""
				INSERT INTO unit (building_name, unit_no) VALUES (?, ?)
				ON CONFLICT (building_name, unit_no) DO NOTHING
				""", rows));
	}

	/**
	 * 계정이 없는 세대마다 입주민 계정 1개. 비밀번호는 개발용 공통 값(application-dev.properties)이다.
	 * 해시는 일부러 느린 계산이라 한 번만 만들어 같이 쓴다.
	 */
	private int createResidentAccounts() {
		String hash = passwordEncoder.encode(fakePassword);
		List<Object[]> rows = new ArrayList<>();
		for (Building b : BUILDINGS) {
			for (int floor = 1; floor <= FLOORS; floor++) {
				for (int line = 1; line <= b.unitsPerFloor(); line++) {
					String unitNo = unitNo(floor, line);
					rows.add(new Object[] { b.loginIdPrefix() + unitNo, hash, b.name(), unitNo });
				}
			}
		}
		// 아이디가 겹치거나(login_id) 세대에 이미 계정이 있으면(unit_id) 건너뛴다
		return countInserted(jdbc.batchUpdate("""
				INSERT INTO account (login_id, password_hash, role, unit_id)
				SELECT ?, ?, 'RESIDENT', u.id
				  FROM unit u
				 WHERE u.building_name = ? AND u.unit_no = ?
				ON CONFLICT DO NOTHING
				""", rows));
	}

	/** 묶음 저장 결과에서 실제로 들어간 줄 수. 건너뛴 줄은 0 이다. */
	private static int countInserted(int[] results) {
		int sum = 0;
		for (int n : results) {
			sum += Math.max(n, 0);
		}
		return sum;
	}
}

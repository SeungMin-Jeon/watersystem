package com.ukil.watersystem.setting;

import com.ukil.watersystem.auth.LoginProperties;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 전에 쓰는 공개 API (D-025). 로그인하지 않아도 부를 수 있다 (SecurityConfig 에서 허용).
 * - GET /api/public/apartment : 아파트 이름, 동 목록, 비밀번호 최소 길이
 *
 * 로그인 화면은 이 값으로 "가동 / 나동 …" 버튼을 그리고, 입주민이 고른 동과 적은 호수로 아이디를 만든다(ga + 501).
 * 비밀번호 변경 화면은 최소 길이를 칸 아래에 미리 보여 준다 ("6자 이상").
 * 개인정보는 담지 않는다. 아파트 이름, 동 이름, 아이디 앞부분, 비밀번호 규칙만 준다.
 */
@RestController
class PublicApartmentController {

	private final ApartmentSettingRepository apartmentSettingRepository;
	private final JdbcClient jdbc;
	private final LoginProperties loginProperties;

	PublicApartmentController(ApartmentSettingRepository apartmentSettingRepository, JdbcClient jdbc,
			LoginProperties loginProperties) {
		this.apartmentSettingRepository = apartmentSettingRepository;
		this.jdbc = jdbc;
		this.loginProperties = loginProperties;
	}

	/** loginIdPrefix: 이 동 입주민 아이디의 앞부분. 화면은 여기에 호수를 붙여 아이디를 만든다. */
	record Building(String name, String loginIdPrefix) {
	}

	record ApartmentInfo(String apartmentName, List<Building> buildings, int passwordMinLength) {
	}

	@GetMapping("/api/public/apartment")
	ApartmentInfo apartment() {
		String apartmentName = apartmentSettingRepository.findSetting()
			.map(ApartmentSetting::getApartmentName)
			.orElseThrow();
		return new ApartmentInfo(apartmentName, buildings(), loginProperties.passwordMinLength());
	}

	/**
	 * 입주민 계정이 있는 동만, 가나다 순으로 준다. 계정이 없는 동은 로그인할 수 없으니 버튼을 보여 줄 이유가 없다.
	 *
	 * 아이디 앞부분은 코드에 가=ga 표로 적지 않고, 등록된 아이디에서 호수를 뺀 앞부분으로 구한다 (ga501 - 501 = ga).
	 * 아이디는 관리자가 엑셀로 등록하므로(D-011) 다른 아파트가 다른 규칙을 써도 그대로 동작한다.
	 * 한 동에서 앞부분이 섞여 있으면(잘못 등록) 가장 많이 쓰인 것을 고른다.
	 */
	private List<Building> buildings() {
		record PrefixCount(String buildingName, String prefix, long count) {
		}
		List<PrefixCount> rows = jdbc.sql("""
				SELECT u.building_name,
				       left(a.login_id, length(a.login_id) - length(u.unit_no)) AS prefix,
				       count(*) AS cnt
				  FROM account a
				  JOIN unit u ON u.id = a.unit_id
				 WHERE a.role = 'RESIDENT'
				   AND length(a.login_id) > length(u.unit_no)
				   AND right(a.login_id, length(u.unit_no)) = u.unit_no
				 GROUP BY u.building_name, prefix
				""")
			.query((rs, rowNum) -> new PrefixCount(rs.getString(1), rs.getString(2), rs.getLong(3)))
			.list();

		// 동 이름 순(가나다는 유니코드 순서와 같다)으로 정렬하고, 동마다 가장 많이 쓰인 앞부분 하나를 남긴다
		Map<String, PrefixCount> best = new LinkedHashMap<>();
		rows.stream()
			.sorted(Comparator.comparing(PrefixCount::buildingName)
				.thenComparing(Comparator.comparingLong(PrefixCount::count).reversed())
				.thenComparing(PrefixCount::prefix))
			.forEach(row -> best.putIfAbsent(row.buildingName(), row));
		return best.values().stream().map(row -> new Building(row.buildingName(), row.prefix())).toList();
	}
}

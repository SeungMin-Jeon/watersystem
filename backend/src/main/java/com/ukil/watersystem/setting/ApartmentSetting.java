package com.ukil.watersystem.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 아파트별 설정 (V1 apartment_setting, 항상 1행, D-005).
 * 지금은 로그인에 필요한 값만 연결했다. 다른 칸은 그 값을 쓰는 기능을 만들 때 추가한다.
 */
@Entity
@Table(name = "apartment_setting")
public class ApartmentSetting {

	public static final short SINGLE_ROW_ID = 1;

	@Id
	private Short id;

	/** 아파트 이름. 로그인 화면 맨 위와 브라우저 탭 제목에 쓴다. */
	@Column(name = "apartment_name", nullable = false)
	private String apartmentName;

	/** 로그인 유지 기간(일). 마지막으로 사용한 때부터 센다 (D-018). 비어 있으면 아직 정하지 않은 것이다. */
	@Column(name = "login_keep_days")
	private Short loginKeepDays;

	protected ApartmentSetting() {
	}

	public String getApartmentName() {
		return apartmentName;
	}

	public Short getLoginKeepDays() {
		return loginKeepDays;
	}
}

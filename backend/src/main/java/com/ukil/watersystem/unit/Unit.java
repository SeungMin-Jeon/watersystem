package com.ukil.watersystem.unit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 세대 (V2 unit 테이블). 동 이름은 한글 그대로(가, 나, ...), 호수는 `501` 형식 (D-013). */
@Entity
@Table(name = "unit")
public class Unit {

	@Id
	private Long id;

	@Column(name = "building_name", nullable = false)
	private String buildingName;

	@Column(name = "unit_no", nullable = false)
	private String unitNo;

	protected Unit() {
	}

	public Long getId() {
		return id;
	}

	public String getBuildingName() {
		return buildingName;
	}

	public String getUnitNo() {
		return unitNo;
	}
}

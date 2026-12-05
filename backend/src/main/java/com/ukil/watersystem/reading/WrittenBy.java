package com.ukil.watersystem.reading;

/**
 * 값을 누가 적었는지. 화면은 이 값으로 "내가 적음 / 관리사무소가 대신 적음 / …"을 보여 준다 (D-010).
 * DB 의 source(어떻게 들어왔는지)와, 관리자가 남이 적은 값을 고쳤는지를 합쳐 정한다.
 */
public enum WrittenBy {
	/** 입주민이 직접 적음 */
	RESIDENT,
	/** 관리사무소가 대신 적음 (종이로 낸 집, D-009) */
	OFFICE_PROXY,
	/** 입주민이 적은 값을 관리사무소가 고침 */
	OFFICE_EDITED,
	/** 기한이 지나 자동으로 적힘 (D-004) */
	AUTO,
	/** 시작할 때 관리사무소가 넣은 기준값 (D-011) */
	BASELINE;

	/** @param editedByAdmin 마지막으로 고친 계정이 관리자이고, 처음 적은 계정과 다른지 (관리자가 남의 값을 고침) */
	public static WrittenBy of(String source, boolean editedByAdmin) {
		return switch (source) {
			case "RESIDENT" -> editedByAdmin ? OFFICE_EDITED : RESIDENT;
			case "ADMIN_PROXY" -> OFFICE_PROXY;
			case "PENALTY" -> editedByAdmin ? OFFICE_EDITED : AUTO;
			case "BASELINE" -> editedByAdmin ? OFFICE_EDITED : BASELINE;
			default -> throw new IllegalArgumentException(source);
		};
	}
}

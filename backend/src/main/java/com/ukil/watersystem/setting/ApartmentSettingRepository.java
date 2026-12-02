package com.ukil.watersystem.setting;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApartmentSettingRepository extends JpaRepository<ApartmentSetting, Short> {

	default Optional<ApartmentSetting> findSetting() {
		return findById(ApartmentSetting.SINGLE_ROW_ID);
	}
}

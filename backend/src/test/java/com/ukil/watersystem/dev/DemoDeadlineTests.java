package com.ukil.watersystem.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 시연용 이번 달 기한 (D-041): 기한 10일, 3일 늦춤 */
class DemoDeadlineTests {

	@ParameterizedTest(name = "{0}에 {1}월 기한 → {2}")
	@CsvSource(delimiter = '|', textBlock = """
			# 오늘       | 회차 달   | 기한
			2026-12-05 | 2026-12 | 2026-12-10
			2026-12-10 | 2026-12 | 2026-12-10
			2026-12-14 | 2026-12 | 2026-12-17
			2026-12-30 | 2026-12 | 2026-12-31
			2026-12-14 | 2026-11 | 2026-11-10
			""")
	void deadline(LocalDate today, YearMonth month, LocalDate expected) {
		assertThat(DevFakeReadings.demoDeadline(month, 10, today)).isEqualTo(expected);
	}
}

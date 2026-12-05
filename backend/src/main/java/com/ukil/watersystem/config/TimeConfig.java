package com.ukil.watersystem.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * "지금"을 알려 주는 시계. 코드에서 LocalDate.now() 를 직접 부르지 않고 이 시계를 받아 쓴다.
 * 시험할 때 시계를 바꿔 끼우면 "기한 전", "기한 지남" 같은 날짜 상황을 마음대로 만들 수 있다.
 *
 * "이번 달"은 아파트가 있는 곳의 날짜로 센다. DB 의 시각 변환(hibernate.jdbc.time_zone)과 같은 Asia/Seoul 이다.
 */
@Configuration
public class TimeConfig {

	public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	@Bean
	Clock clock() {
		return Clock.system(ZONE);
	}
}

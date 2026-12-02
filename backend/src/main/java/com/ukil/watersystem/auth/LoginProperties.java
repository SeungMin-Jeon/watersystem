package com.ukil.watersystem.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 로그인 정책 (데모용 잠정). application.properties 의 app.login.* 값.
 *
 * @param maxFailedAttempts 연속으로 이만큼 틀리면 잠근다 (D-020)
 * @param lockDuration      잠그는 시간 (D-020)
 * @param passwordMinLength 비밀번호 최소 길이 (D-021)
 */
@ConfigurationProperties(prefix = "app.login")
public record LoginProperties(int maxFailedAttempts, Duration lockDuration, int passwordMinLength) {
}

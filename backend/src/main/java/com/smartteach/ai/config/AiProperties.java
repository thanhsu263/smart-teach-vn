package com.smartteach.ai.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code app.ai}. {@code provider} is {@code claude} (real API, needs
 * {@code apiKey}), {@code fake} (tests, local UI work) or empty (feature off).
 */
@ConfigurationProperties("app.ai")
public record AiProperties(
        String provider,
        String apiKey,
        String model,
        int dailyQuota,
        int demoDailyQuota,
        String demoEmail,
        ZoneId quotaZone) {

    public AiProperties {
        provider = provider == null ? "" : provider.trim();
        quotaZone = quotaZone == null ? ZoneId.of("Asia/Ho_Chi_Minh") : quotaZone;
    }
}

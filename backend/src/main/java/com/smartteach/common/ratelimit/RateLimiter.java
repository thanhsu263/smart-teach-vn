package com.smartteach.common.ratelimit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * One token bucket per (rule, key), kept in Redis so every backend instance counts the same
 * requests. The bucket logic runs as a Lua script: Redis executes it atomically.
 */
@Slf4j
@Component
public class RateLimiter {

    static final String KEY_PREFIX = "ratelimit:";
    private static final RedisScript<Long> TOKEN_BUCKET =
            RedisScript.of(new ClassPathResource("redis/token_bucket.lua"), Long.class);

    private final RateLimitProperties properties;
    private final StringRedisTemplate redis;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    public RateLimiter(RateLimitProperties properties, StringRedisTemplate redis, Clock clock,
                       MeterRegistry meterRegistry) {
        this.properties = properties;
        this.redis = redis;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
    }

    /** Throws {@link RateLimitedException} when {@code key} has used up its limit for {@code rule}. */
    public void check(RateLimitRule rule, String key) {
        if (!properties.enabled()) {
            return;
        }
        RateLimitProperties.Limit limit = properties.limit(rule);
        String bucketKey = KEY_PREFIX + rule + ":" + key.toLowerCase(Locale.ROOT);
        Long waitMs;
        try {
            // The time comes from our clock, not Redis, so tests can move it. Small clock drift
            // between instances only shifts a refill by that much.
            waitMs = redis.execute(TOKEN_BUCKET, List.of(bucketKey), String.valueOf(limit.capacity()),
                    String.valueOf(limit.period().toMillis()), String.valueOf(clock.millis()));
        } catch (DataAccessException e) {
            // Fail open: losing the limit for a while is better than refusing every login.
            log.warn("Rate limit {} skipped, Redis is not reachable: {}", rule, e.getMessage());
            return;
        }
        if (waitMs != null && waitMs > 0) {
            rejected(rule).increment();
            // Round up so the client never retries a moment too early.
            throw new RateLimitedException(Math.max(1, (waitMs + 999) / 1000));
        }
    }

    private Counter rejected(RateLimitRule rule) {
        return Counter.builder("smartteach.ratelimit.rejected")
                .description("Requests refused with 429")
                .tag("rule", rule.name().toLowerCase(Locale.ROOT))
                .register(meterRegistry);
    }
}

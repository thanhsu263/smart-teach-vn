package com.smartteach.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class RateLimiterTest {

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redis;

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    @BeforeAll
    static void connect() {
        connectionFactory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redis = new StringRedisTemplate(connectionFactory);
    }

    @AfterAll
    static void disconnect() {
        connectionFactory.destroy();
    }

    @BeforeEach
    void emptyRedis() {
        redis.execute(connection -> {
            connection.serverCommands().flushAll();
            return null;
        }, true);
    }

    private RateLimiter limiter(boolean enabled, StringRedisTemplate template) {
        var limit = new RateLimitProperties.Limit(2, Duration.ofMinutes(1));
        var properties = new RateLimitProperties(enabled, Map.of(RateLimitRule.LOGIN, limit));
        return new RateLimiter(properties, template, clock, meters);
    }

    private RateLimiter limiter(boolean enabled) {
        return limiter(enabled, redis);
    }

    @Test
    void rejectsOverTheLimitWithRetryAfterAndCountsIt() {
        RateLimiter limiter = limiter(true);
        limiter.check(RateLimitRule.LOGIN, "1.2.3.4|a@x.vn");
        limiter.check(RateLimitRule.LOGIN, "1.2.3.4|a@x.vn");

        assertThatThrownBy(() -> limiter.check(RateLimitRule.LOGIN, "1.2.3.4|a@x.vn"))
                .isInstanceOfSatisfying(RateLimitedException.class,
                        ex -> assertThat(ex.getRetryAfterSeconds()).isEqualTo(30));
        assertThat(meters.counter("smartteach.ratelimit.rejected", "rule", "login").count()).isEqualTo(1);
    }

    @Test
    void tokensComeBackOverTime() {
        RateLimiter limiter = limiter(true);
        limiter.check(RateLimitRule.LOGIN, "k");
        limiter.check(RateLimitRule.LOGIN, "k");

        now = now.plusSeconds(30); // capacity 2 per minute: one token every 30 s
        limiter.check(RateLimitRule.LOGIN, "k");
        assertThatThrownBy(() -> limiter.check(RateLimitRule.LOGIN, "k")).isInstanceOf(RateLimitedException.class);
    }

    @Test
    void keysAreSeparateAndCaseInsensitive() {
        RateLimiter limiter = limiter(true);
        limiter.check(RateLimitRule.LOGIN, "ip|A@x.vn");
        limiter.check(RateLimitRule.LOGIN, "ip|a@x.vn");

        assertThatThrownBy(() -> limiter.check(RateLimitRule.LOGIN, "ip|a@X.vn"))
                .isInstanceOf(RateLimitedException.class);
        limiter.check(RateLimitRule.LOGIN, "ip|b@x.vn");
    }

    @Test
    void twoInstancesShareOneBucket() {
        RateLimiter first = limiter(true);
        RateLimiter second = limiter(true);
        first.check(RateLimitRule.LOGIN, "k");
        second.check(RateLimitRule.LOGIN, "k");

        assertThatThrownBy(() -> first.check(RateLimitRule.LOGIN, "k")).isInstanceOf(RateLimitedException.class);
    }

    @Test
    void bucketExpiresAfterOnePeriod() {
        limiter(true).check(RateLimitRule.LOGIN, "k");

        Long ttl = redis.getExpire(RateLimiter.KEY_PREFIX + "LOGIN:k");
        assertThat(ttl).isBetween(1L, 60L);
    }

    @Test
    void disabledLimiterAllowsEverythingAndStoresNothing() {
        RateLimiter limiter = limiter(false);
        for (int i = 0; i < 10; i++) {
            limiter.check(RateLimitRule.LOGIN, "k");
        }
        assertThat(redis.keys(RateLimiter.KEY_PREFIX + "*")).isEmpty();
    }

    @Test
    void allowsRequestsWhenRedisIsDown() {
        StringRedisTemplate broken = mock(StringRedisTemplate.class, invocation -> {
            throw new RedisConnectionFailureException("connection refused");
        });
        RateLimiter limiter = limiter(true, broken);
        for (int i = 0; i < 5; i++) {
            limiter.check(RateLimitRule.LOGIN, "k");
        }
    }

    @Test
    void missingRuleConfigFailsLoudly() {
        RateLimiter limiter = limiter(true);
        assertThatThrownBy(() -> limiter.check(RateLimitRule.REGISTER, "k"))
                .isInstanceOf(IllegalStateException.class);
    }
}

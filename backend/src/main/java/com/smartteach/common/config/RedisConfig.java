package com.smartteach.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Redis holds what several backend instances must share: live rooms, rate-limit buckets and the
 * pub/sub channels that tell every instance about a change. Each feature registers its own
 * listener on this container, so common code does not depend on the features.
 */
@Configuration
public class RedisConfig {

    /** Same name as Spring Boot's container, so Boot's one backs off and there is only one. */
    @Bean
    RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        // One thread keeps messages in the order Redis delivered them (the default starts a
        // thread per message). Not a bean: any Executor bean would replace Spring Boot's own.
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setThreadNamePrefix("redis-events-");
        executor.setDaemon(true);
        executor.initialize();
        container.setTaskExecutor(executor);
        return container;
    }
}

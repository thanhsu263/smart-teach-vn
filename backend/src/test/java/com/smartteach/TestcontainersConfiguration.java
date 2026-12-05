package com.smartteach;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL, Redis and a real S3-compatible store (RustFS) for integration tests, the same
 * images as docker-compose.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final int S3_PORT = 9000;
    /** Test-only keys for the throwaway container. */
    private static final String ACCESS_KEY = "test-access-key";
    private static final String SECRET_KEY = "test-secret-key";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        // PostgreSQL 18 with pgvector; the module only accepts images it knows as "postgres".
        return new PostgreSQLContainer(
                DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redisContainer() {
        return new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);
    }

    @Bean
    GenericContainer<?> rustfsContainer() {
        return new GenericContainer<>("rustfs/rustfs:1.0.7")
                .withEnv("RUSTFS_ACCESS_KEY", ACCESS_KEY)
                .withEnv("RUSTFS_SECRET_KEY", SECRET_KEY)
                .withEnv("RUSTFS_VOLUMES", "/data")
                .withExposedPorts(S3_PORT)
                .waitingFor(Wait.forHttp("/health").forPort(S3_PORT));
    }

    /** There is no ServiceConnection for S3, so the container's address is passed as properties. */
    @Bean
    DynamicPropertyRegistrar storageProperties(@Qualifier("rustfsContainer") GenericContainer<?> rustfsContainer) {
        return registry -> {
            registry.add("app.storage.endpoint",
                    () -> "http://" + rustfsContainer.getHost() + ":" + rustfsContainer.getMappedPort(S3_PORT));
            registry.add("app.storage.region", () -> "us-east-1");
            registry.add("app.storage.bucket", () -> "smartteach-test");
            registry.add("app.storage.access-key", () -> ACCESS_KEY);
            registry.add("app.storage.secret-key", () -> SECRET_KEY);
            registry.add("app.storage.create-bucket", () -> "true");
        };
    }
}

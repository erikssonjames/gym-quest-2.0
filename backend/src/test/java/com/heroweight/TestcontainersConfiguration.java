package com.heroweight;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import com.adobe.testing.s3mock.testcontainers.S3MockContainer;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** What tests run against in Docker: a throwaway PostgreSQL, the same major version as production, and an object store. */

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** The bucket the test profile's storage settings name. */
    static final String BUCKET = "heroweight-media";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18-alpine");
    }

    /** A throwaway object store for videos: the S3Mock that docker compose runs for development. */
    @Bean
    S3MockContainer s3Mock() {
        return new S3MockContainer("5.2.3").withInitialBuckets(BUCKET);
    }

    /** Points the backend at that store, also for the addresses it signs. */
    @Bean
    DynamicPropertyRegistrar objectStoreEndpoint(S3MockContainer store) {
        return registry -> {
            registry.add("heroweight.media.storage.endpoint", store::getHttpEndpoint);
            registry.add("heroweight.media.storage.public-endpoint", store::getHttpEndpoint);
            registry.add("heroweight.media.storage.bucket", () -> BUCKET);
        };
    }
}

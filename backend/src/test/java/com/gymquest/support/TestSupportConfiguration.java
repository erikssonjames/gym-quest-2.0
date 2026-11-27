package com.gymquest.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;

/** Test doubles for the outside world: the mail server, and Google and Apple as issuers of ID tokens. */
@TestConfiguration(proxyBeanMethods = false)
public class TestSupportConfiguration {

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    @Bean(destroyMethod = "stop")
    TestIdentityProvider testIdentityProvider() {
        return new TestIdentityProvider();
    }

    /** Points the backend at the test provider's keys instead of Google's and Apple's. */
    @Bean
    DynamicPropertyRegistrar socialSignInKeys(TestIdentityProvider provider) {
        return registry -> {
            registry.add("gymquest.identity.google.jwk-set-uri", provider::jwksUri);
            registry.add("gymquest.identity.apple.jwk-set-uri", provider::jwksUri);
        };
    }
}

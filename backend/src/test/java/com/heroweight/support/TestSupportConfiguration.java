package com.heroweight.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * Test doubles for the outside world: the mail server, Google and Apple as issuers of ID tokens,
 * the programs that look into video files, the push service, and the AI that builds workouts.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestSupportConfiguration {

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    /** Reads what a test video says about itself, in place of ffprobe and ffmpeg. */
    @Bean
    @Primary
    ScriptedVideoInspector scriptedVideoInspector() {
        return new ScriptedVideoInspector();
    }

    /** Takes the pushes in place of Expo's push service. */
    @Bean
    @Primary
    RecordingPushSender recordingPushSender() {
        return new RecordingPushSender();
    }

    /** Builds workouts in place of Claude. */
    @Bean
    @Primary
    ScriptedCoach scriptedCoach() {
        return new ScriptedCoach();
    }

    @Bean(destroyMethod = "stop")
    TestIdentityProvider testIdentityProvider() {
        return new TestIdentityProvider();
    }

    /** Points the backend at the test provider's keys instead of Google's and Apple's. */
    @Bean
    DynamicPropertyRegistrar socialSignInKeys(TestIdentityProvider provider) {
        return registry -> {
            registry.add("heroweight.identity.google.jwk-set-uri", provider::jwksUri);
            registry.add("heroweight.identity.apple.jwk-set-uri", provider::jwksUri);
        };
    }
}

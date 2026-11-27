package com.gymquest.identity.config;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code gymquest.identity}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "gymquest.identity")
public record IdentityProperties(
        String tokenSecret,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration refreshReuseGrace,
        Duration sessionRetention,
        Duration accountDeletionGrace,
        Duration emailVerificationCodeTtl,
        Duration passwordResetCodeTtl,
        Duration emailCodeCooldown,
        int emailCodeMaxAttempts,
        int maxFailedLogins,
        Duration loginLockDuration,
        List<String> adminEmails,
        Provider google,
        Provider apple) {

    public IdentityProperties {
        adminEmails = adminEmails == null
                ? List.of()
                : adminEmails.stream()
                        .map(email -> email.strip().toLowerCase(Locale.ROOT))
                        .toList();
    }

    /** How ID tokens of one sign-in provider are checked. With no client ids the provider is switched off. */
    public record Provider(List<String> clientIds, String jwkSetUri, List<String> issuers) {

        public Provider {
            clientIds = clientIds == null ? List.of() : List.copyOf(clientIds);
            issuers = issuers == null ? List.of() : List.copyOf(issuers);
        }

        public boolean enabled() {
            return !clientIds.isEmpty();
        }
    }
}

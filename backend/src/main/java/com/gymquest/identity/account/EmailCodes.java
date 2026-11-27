package com.gymquest.identity.account;

import com.gymquest.identity.config.IdentityProperties;
import com.gymquest.identity.config.Secrets;
import com.gymquest.platform.AfterCommit;
import com.gymquest.platform.ApiException;
import com.gymquest.platform.Ids;
import com.gymquest.platform.Mailer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The six-digit codes that prove someone can read an email address. The user types the code into
 * the app, so no link has to find its way from a mail client back into the app.
 */
@Service
public class EmailCodes {

    private final EmailCodeRepository codes;
    private final IdentityProperties properties;
    private final Mailer mailer;
    private final Clock clock;

    EmailCodes(EmailCodeRepository codes, IdentityProperties properties, Mailer mailer, Clock clock) {
        this.codes = codes;
        this.properties = properties;
        this.mailer = mailer;
        this.clock = clock;
    }

    /**
     * Emails a fresh code, replacing any earlier one. Returns false, and sends nothing, when the last
     * code went out too recently: a guard against using the service to flood someone's inbox.
     */
    @Transactional
    public boolean send(UserAccount user, EmailCodePurpose purpose) {
        if (user.getEmail() == null) {
            return false;
        }
        Instant now = clock.instant();
        Optional<EmailCode> existing = codes.findByUserIdAndPurpose(user.getId(), purpose);
        if (existing.isPresent()
                && existing.get().getCreatedAt().plus(properties.emailCodeCooldown()).isAfter(now)) {
            return false;
        }

        String code = Secrets.sixDigitCode();
        Duration ttl = ttl(purpose);
        EmailCode stored = existing.orElse(null);
        if (stored == null) {
            var id = Ids.newId();
            codes.save(new EmailCode(id, user.getId(), purpose, hash(id.toString(), code), now, now.plus(ttl)));
        } else {
            stored.reissue(hash(stored.getId().toString(), code), now, now.plus(ttl));
        }

        String to = user.getEmail();
        AfterCommit.run("sending the " + purpose + " email", () -> mailer.send(to, subject(purpose), text(purpose, code, ttl)));
        return true;
    }

    /**
     * Uses up the code, or throws {@code invalid_code}. A wrong guess is counted even though this throws,
     * so callers must let the transaction commit: {@code @Transactional(noRollbackFor = ApiException.class)}.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public void redeem(UserAccount user, EmailCodePurpose purpose, String code) {
        EmailCode stored = codes.findByUserIdAndPurpose(user.getId(), purpose).orElseThrow(EmailCodes::invalid);
        if (stored.getExpiresAt().isBefore(clock.instant())
                || stored.getAttempts() >= properties.emailCodeMaxAttempts()) {
            throw invalid();
        }
        if (!Secrets.matches(hash(stored.getId().toString(), code), stored.getCodeHash())) {
            stored.recordFailedAttempt();
            throw invalid();
        }
        codes.delete(stored);
    }

    @Transactional
    public int deleteExpired() {
        return codes.deleteExpired(clock.instant());
    }

    public static ApiException invalid() {
        return new ApiException(
                HttpStatus.BAD_REQUEST, "invalid_code", "That code is wrong or has expired. Ask for a new one.");
    }

    private Duration ttl(EmailCodePurpose purpose) {
        return switch (purpose) {
            case VERIFY_EMAIL -> properties.emailVerificationCodeTtl();
            case RESET_PASSWORD -> properties.passwordResetCodeTtl();
        };
    }

    private static String hash(String salt, String code) {
        return Secrets.sha256(salt + ":" + code);
    }

    private static String subject(EmailCodePurpose purpose) {
        return switch (purpose) {
            case VERIFY_EMAIL -> "Confirm your email for GymQuest";
            case RESET_PASSWORD -> "Reset your GymQuest password";
        };
    }

    private static String text(EmailCodePurpose purpose, String code, Duration ttl) {
        String action = switch (purpose) {
            case VERIFY_EMAIL -> "confirm your email address";
            case RESET_PASSWORD -> "choose a new password";
        };
        String ignore = switch (purpose) {
            case VERIFY_EMAIL -> "If you did not create a GymQuest account, you can ignore this email.";
            case RESET_PASSWORD ->
                "If you did not ask to reset your password, you can ignore this email. Your password stays as it is.";
        };
        return """
                Your GymQuest code is %s

                Enter it in the app to %s. It works for %d minutes.

                %s
                """
                .formatted(code, action, ttl.toMinutes(), ignore);
    }
}

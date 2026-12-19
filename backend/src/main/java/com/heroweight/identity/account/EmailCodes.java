package com.heroweight.identity.account;

import com.heroweight.identity.config.IdentityProperties;
import com.heroweight.identity.config.Secrets;
import com.heroweight.platform.AfterCommit;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.EmailContent;
import com.heroweight.platform.Ids;
import com.heroweight.platform.Mailer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The six-digit codes that prove someone can read an email address: one to create an account, one
 * to reset a password. The user types the code into the app, so no link has to find its way from a
 * mail client back into the app.
 *
 * <p>Every code is short-lived, stops working after a few wrong guesses, and can only be requested
 * again after a pause. Only a hash of it is stored.
 */
@Service
public class EmailCodes {

    private final EmailCodeRepository codes;
    private final PendingSignUpRepository signUps;
    private final IdentityProperties properties;
    private final Mailer mailer;
    private final Clock clock;

    EmailCodes(
            EmailCodeRepository codes,
            PendingSignUpRepository signUps,
            IdentityProperties properties,
            Mailer mailer,
            Clock clock) {
        this.codes = codes;
        this.signUps = signUps;
        this.properties = properties;
        this.mailer = mailer;
        this.clock = clock;
    }

    /**
     * Emails a code for creating an account with this (normalised) address, replacing any earlier one.
     * Returns false, and sends nothing, when the last code went out too recently: a guard against
     * using the service to flood someone's inbox.
     */
    @Transactional
    public boolean sendSignUpCode(String email) {
        Instant now = clock.instant();
        Optional<PendingSignUp> existing = signUps.findByEmail(email);
        if (existing.isPresent() && sentRecently(existing.get().getCreatedAt(), now)) {
            return false;
        }

        String code = Secrets.sixDigitCode();
        Duration ttl = properties.signUpCodeTtl();
        if (existing.isPresent()) {
            PendingSignUp pending = existing.get();
            pending.reissue(hash(pending.getId().toString(), code), now, now.plus(ttl));
        } else {
            var id = Ids.newId();
            signUps.save(new PendingSignUp(id, email, hash(id.toString(), code), now, now.plus(ttl)));
        }

        send(email, "Your HeroWeight sign-up code", EmailContent.titled("Your sign-up code")
                .paragraph("Enter this code in the HeroWeight app to finish creating your account.")
                .code(code)
                .paragraph("The code works for %d minutes.".formatted(ttl.toMinutes()))
                .finePrint("If you did not ask for this, you can ignore this email. "
                        + "No account is created without the code."));
        return true;
    }

    /**
     * Uses up the sign-up code for this (normalised) address, or throws {@code invalid_code}. A wrong
     * guess is counted even though this throws, so callers must let the transaction commit:
     * {@code @Transactional(noRollbackFor = ApiException.class)}.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public void redeemSignUpCode(String email, String code) {
        PendingSignUp pending = signUps.findForUpdate(email).orElseThrow(EmailCodes::invalid);
        if (unusable(pending.getExpiresAt(), pending.getAttempts())) {
            throw invalid();
        }
        if (!Secrets.matches(hash(pending.getId().toString(), code), pending.getCodeHash())) {
            pending.recordFailedAttempt();
            throw invalid();
        }
        signUps.delete(pending);
    }

    /**
     * Emails a password-reset code to the account's address, replacing any earlier one. Returns false,
     * and sends nothing, when the account has no address or the last code went out too recently.
     */
    @Transactional
    public boolean sendPasswordResetCode(UserAccount user) {
        if (user.getEmail() == null) {
            return false;
        }
        Instant now = clock.instant();
        Optional<EmailCode> existing = codes.findByUserIdAndPurpose(user.getId(), EmailCodePurpose.RESET_PASSWORD);
        if (existing.isPresent() && sentRecently(existing.get().getCreatedAt(), now)) {
            return false;
        }

        String code = Secrets.sixDigitCode();
        Duration ttl = properties.passwordResetCodeTtl();
        if (existing.isPresent()) {
            EmailCode stored = existing.get();
            stored.reissue(hash(stored.getId().toString(), code), now, now.plus(ttl));
        } else {
            var id = Ids.newId();
            codes.save(new EmailCode(
                    id, user.getId(), EmailCodePurpose.RESET_PASSWORD, hash(id.toString(), code), now, now.plus(ttl)));
        }

        send(user.getEmail(), "Reset your HeroWeight password", EmailContent.titled("Reset your password")
                .paragraph("Enter this code in the HeroWeight app to choose a new password.")
                .code(code)
                .paragraph("The code works for %d minutes.".formatted(ttl.toMinutes()))
                .finePrint("If you did not ask to reset your password, you can ignore this email. "
                        + "Your password stays as it is."));
        return true;
    }

    /** Uses up the account's password-reset code, or throws {@code invalid_code}. Commits a wrong guess, as above. */
    @Transactional(noRollbackFor = ApiException.class)
    public void redeemPasswordResetCode(UserAccount user, String code) {
        EmailCode stored = codes.findByUserIdAndPurpose(user.getId(), EmailCodePurpose.RESET_PASSWORD)
                .orElseThrow(EmailCodes::invalid);
        if (unusable(stored.getExpiresAt(), stored.getAttempts())) {
            throw invalid();
        }
        if (!Secrets.matches(hash(stored.getId().toString(), code), stored.getCodeHash())) {
            stored.recordFailedAttempt();
            throw invalid();
        }
        codes.delete(stored);
    }

    /** Removes codes and pending sign-ups that have expired. Returns how many. */
    @Transactional
    public int deleteExpired() {
        Instant now = clock.instant();
        return codes.deleteExpired(now) + signUps.deleteExpired(now);
    }

    public static ApiException invalid() {
        return new ApiException(
                HttpStatus.BAD_REQUEST, "invalid_code", "That code is wrong or has expired. Ask for a new one.");
    }

    public static ApiException sentRecently() {
        return new ApiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "code_sent_recently",
                "We just sent you a code. Check your inbox, or try again in a minute.");
    }

    private boolean sentRecently(Instant sentAt, Instant now) {
        return sentAt.plus(properties.emailCodeCooldown()).isAfter(now);
    }

    private boolean unusable(Instant expiresAt, int attempts) {
        return expiresAt.isBefore(clock.instant()) || attempts >= properties.emailCodeMaxAttempts();
    }

    private void send(String to, String subject, EmailContent content) {
        AfterCommit.run("sending \"" + subject + "\"", () -> mailer.send(to, subject, content));
    }

    private static String hash(String salt, String code) {
        return Secrets.sha256(salt + ":" + code);
    }
}

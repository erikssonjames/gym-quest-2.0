package com.heroweight.identity.account;

import com.heroweight.platform.ApiException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Hashes and checks passwords. Stored hashes name their algorithm, so it can change without a reset. */
@Component
public class Passwords {

    // bcrypt reads at most 72 bytes; anything longer would be silently cut off, so it is refused instead.
    private static final int MAX_BYTES = 72;

    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    // Checked when the email is unknown, so that answer takes as long as a wrong password does.
    private final String decoyHash = encoder.encode("no account has this password");

    public String hash(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "password_too_long", "Choose a shorter password.");
        }
        return encoder.encode(password);
    }

    public boolean matches(String password, String hash) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return false;
        }
        if (hash == null) {
            encoder.matches(password, decoyHash);
            return false;
        }
        return encoder.matches(password, hash);
    }

    public boolean needsRehash(String hash) {
        return encoder.upgradeEncoding(hash);
    }
}

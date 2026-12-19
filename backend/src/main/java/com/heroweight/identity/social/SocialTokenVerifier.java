package com.heroweight.identity.social;

import com.heroweight.identity.account.SocialProvider;
import com.heroweight.identity.config.IdentityProperties;
import com.heroweight.identity.config.Secrets;
import com.heroweight.platform.ApiException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Checks the ID token the app got from Google or Apple: signed by the provider's published keys,
 * issued by the provider, meant for this app, and not expired.
 */
@Component
public class SocialTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(SocialTokenVerifier.class);

    /** What the provider vouches for. {@code email} and {@code name} may be null. */
    public record SocialIdentity(
            SocialProvider provider, String subject, String email, boolean emailVerified, String name) {}

    private final Map<SocialProvider, JwtDecoder> decoders = new EnumMap<>(SocialProvider.class);

    SocialTokenVerifier(IdentityProperties properties) {
        register(SocialProvider.GOOGLE, properties.google());
        register(SocialProvider.APPLE, properties.apple());
    }

    private void register(SocialProvider provider, IdentityProperties.Provider config) {
        if (config == null || !config.enabled()) {
            log.info("{} sign-in is off: no client ids configured", provider);
            return;
        }
        // The provider's keys are fetched on first use and cached.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(config.jwkSetUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>(
                        "iss", issuer -> issuer != null && config.issuers().contains(issuer.toString())),
                new JwtClaimValidator<List<String>>(
                        "aud",
                        audience -> audience != null
                                && audience.stream().anyMatch(config.clientIds()::contains))));
        decoders.put(provider, decoder);
    }

    /**
     * @param nonce the value the app passed to the provider when it started the sign-in, if it used one.
     *     The token must then carry it, either as is or as its SHA-256 hex digest (Apple's convention).
     */
    public SocialIdentity verify(SocialProvider provider, String idToken, String nonce) {
        JwtDecoder decoder = decoders.get(provider);
        if (decoder == null) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "provider_unavailable",
                    "That way of signing in is not available right now.");
        }

        Jwt token;
        try {
            token = decoder.decode(idToken);
        } catch (BadJwtException e) {
            log.atInfo().addKeyValue("provider", provider).log("ID token rejected: {}", e.getMessage());
            throw rejected();
        } catch (JwtException e) {
            // Not the token's fault: most likely the provider's keys could not be fetched.
            log.atError().addKeyValue("provider", provider).setCause(e).log("ID token could not be checked");
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "provider_unavailable",
                    "That way of signing in is not available right now.");
        }

        if (nonce != null && !nonce.isBlank()) {
            String claimed = token.getClaimAsString("nonce");
            if (!Secrets.matches(nonce, claimed) && !Secrets.matches(Secrets.sha256(nonce), claimed)) {
                log.atInfo().addKeyValue("provider", provider).log("ID token rejected: nonce mismatch");
                throw rejected();
            }
        }

        String email = token.getClaimAsString("email");
        // Google sends a boolean, Apple has sent the string "true".
        Object verified = token.getClaim("email_verified");
        boolean emailVerified = email != null && verified != null && Boolean.parseBoolean(verified.toString());
        return new SocialIdentity(provider, token.getSubject(), email, emailVerified, token.getClaimAsString("name"));
    }

    private static ApiException rejected() {
        return new ApiException(
                HttpStatus.UNAUTHORIZED, "invalid_id_token", "We could not confirm that sign-in. Try again.");
    }
}

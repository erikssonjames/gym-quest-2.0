package com.heroweight.identity.session;

import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.Role;
import com.heroweight.identity.config.IdentityProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Issues and reads access tokens: short-lived JWTs signed with a secret only this service knows.
 * A token names the user, the auth session and the roles, and says whether the account is banned,
 * so a request is authorised without a database lookup. It cannot be revoked; it simply runs out,
 * and the session decides whether a new one is issued.
 */
@Component
public class AccessTokens {

    private static final String ISSUER = "heroweight";
    private static final String SESSION_CLAIM = "sid";
    private static final String ROLES_CLAIM = "roles";
    private static final String BANNED_CLAIM = "banned";

    public record AccessToken(String value, Instant expiresAt) {}

    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final IdentityProperties properties;
    private final Clock clock;

    AccessTokens(IdentityProperties properties, Clock clock) {
        byte[] secret = properties.tokenSecret() == null
                ? new byte[0]
                : properties.tokenSecret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException(
                    "heroweight.identity.token-secret (AUTH_TOKEN_SECRET) must be at least 32 characters long");
        }
        SecretKey key = new SecretKeySpec(secret, "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        this.properties = properties;
        this.clock = clock;
    }

    /** @param banned the account is banned: the token then opens the account's own pages and its sanctions only */
    public AccessToken issue(UUID userId, UUID sessionId, Set<Role> roles, boolean banned) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(SESSION_CLAIM, sessionId.toString())
                .claim(ROLES_CLAIM, roles.stream().map(Role::name).sorted().toList());
        if (banned) {
            claims.claim(BANNED_CLAIM, true);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value =
                encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new AccessToken(value, expiresAt);
    }

    JwtDecoder decoder() {
        return decoder;
    }

    /** Whether a verified token belongs to a banned account. */
    static boolean isBanned(Jwt jwt) {
        return Boolean.TRUE.equals(jwt.getClaimAsBoolean(BANNED_CLAIM));
    }

    /** Who a verified token speaks for. A role this build does not know is ignored. */
    static CurrentUser currentUser(Jwt jwt) {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        List<String> names = jwt.getClaimAsStringList(ROLES_CLAIM);
        if (names != null) {
            for (String name : names) {
                try {
                    roles.add(Role.valueOf(name));
                } catch (IllegalArgumentException unknown) {
                    // Issued by a newer build that has more roles.
                }
            }
        }
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()), UUID.fromString(jwt.getClaimAsString(SESSION_CLAIM)), roles);
    }
}

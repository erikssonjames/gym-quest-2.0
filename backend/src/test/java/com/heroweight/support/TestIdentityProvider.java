package com.heroweight.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

/**
 * Plays Google and Apple in tests: publishes a signing key the way they do, and issues ID tokens signed
 * with it. The backend is pointed at {@link #jwksUri()} and verifies these tokens exactly as it would real ones.
 */
public class TestIdentityProvider {

    public static final String GOOGLE_ISSUER = "https://accounts.google.com";
    public static final String GOOGLE_CLIENT_ID = "test-google-client";
    public static final String APPLE_ISSUER = "https://appleid.apple.com";
    public static final String APPLE_CLIENT_ID = "com.jameseriksson.heroweight";

    private final RSAKey key;
    private final RSAKey strangerKey;
    private final HttpServer server;

    public TestIdentityProvider() {
        try {
            key = new RSAKeyGenerator(2048).keyID("test-key").generate();
            strangerKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
            byte[] jwks = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/keys", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                try (var body = exchange.getResponseBody()) {
                    body.write(jwks);
                }
            });
            server.start();
        } catch (JOSEException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public String jwksUri() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/keys";
    }

    public void stop() {
        server.stop(0);
    }

    /** A valid Google ID token for the app. {@code claims} are added on top of the standard ones. */
    public String googleToken(String subject, Map<String, Object> claims) {
        return token(key, GOOGLE_ISSUER, GOOGLE_CLIENT_ID, subject, Instant.now().plusSeconds(600), claims);
    }

    public String appleToken(String subject, Map<String, Object> claims) {
        return token(key, APPLE_ISSUER, APPLE_CLIENT_ID, subject, Instant.now().plusSeconds(600), claims);
    }

    /** A token the provider issued to some other app. */
    public String googleTokenForAnotherApp(String subject, Map<String, Object> claims) {
        return token(key, GOOGLE_ISSUER, "someone-elses-client", subject, Instant.now().plusSeconds(600), claims);
    }

    /** A token that looks right but was not signed by the provider. */
    public String forgedGoogleToken(String subject, Map<String, Object> claims) {
        return token(strangerKey, GOOGLE_ISSUER, GOOGLE_CLIENT_ID, subject, Instant.now().plusSeconds(600), claims);
    }

    public String expiredGoogleToken(String subject, Map<String, Object> claims) {
        return token(key, GOOGLE_ISSUER, GOOGLE_CLIENT_ID, subject, Instant.now().minusSeconds(3600), claims);
    }

    private static String token(
            RSAKey signingKey,
            String issuer,
            String audience,
            String subject,
            Instant expiresAt,
            Map<String, Object> claims) {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .subject(subject)
                .issueTime(Date.from(expiresAt.minusSeconds(600)))
                .expirationTime(Date.from(expiresAt));
        claims.forEach(builder::claim);
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(), builder.build());
        try {
            jwt.sign(new RSASSASigner(signingKey));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        return jwt.serialize();
    }
}

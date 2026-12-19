package com.heroweight.identity.session;

import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.Role;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.LogKeys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Who may call what. Everything needs a valid access token unless it is listed as public here;
 * /api/v1/admin additionally needs the admin role. A banned account is let in to its own pages and
 * its sanctions, and nowhere else.
 */
@Configuration
class SecurityConfig {

    private static final String[] PUBLIC = {
        "/api/v1/meta", "/api/v1/auth/**", "/actuator/health", "/actuator/health/**", "/actuator/info", "/v3/api-docs",
        "/v3/api-docs/**", "/error",
        // The privacy policy, the terms and how to have an account deleted: read by people who
        // have no account, and by the stores.
        "/legal", "/legal/**",
        // Profile pictures, by a random id: an image on a screen is fetched without a token.
        "/api/v1/pictures/*",
    };

    /**
     * What a banned account can still reach: its own account, so that it can sign out, change its
     * password or delete itself, and its sanctions, so that it can read why and appeal.
     */
    private static final String[] OPEN_TO_BANNED = {"/api/v1/me", "/api/v1/sanctions"};

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AccessTokens accessTokens,
            Environment environment,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver)
            throws Exception {
        // Refusals are passed to the API's exception handling, so they leave as problem documents like every other error.
        AuthenticationEntryPoint unauthenticated =
                (request, response, exception) -> exceptionResolver.resolveException(request, response, null, exception);
        AccessDeniedHandler forbidden =
                (request, response, exception) -> exceptionResolver.resolveException(request, response, null, exception);

        return http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests.requestMatchers(PUBLIC)
                        .permitAll()
                        .requestMatchers(metricsOnTheManagementPort(environment))
                        .permitAll()
                        .requestMatchers("/api/v1/admin/**", "/actuator/**")
                        .hasRole(Role.ADMIN.name())
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.decoder(accessTokens.decoder())
                                .jwtAuthenticationConverter(SecurityConfig::authenticate))
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(handling ->
                        handling.authenticationEntryPoint(unauthenticated).accessDeniedHandler(forbidden))
                .addFilterAfter(new SignedInLogContextFilter(), BearerTokenAuthenticationFilter.class)
                .addFilterAfter(new BannedAccountFilter(exceptionResolver), SignedInLogContextFilter.class)
                .build();
    }

    /**
     * The metrics are given out without a token on the management port, and only when that is a
     * port of its own: in production the ingress routes the API's port and not that one, so
     * Prometheus inside the cluster reaches them and nobody outside does. Where one port serves
     * both, as on a developer machine, they need an admin's token like the rest of /actuator.
     */
    private static RequestMatcher metricsOnTheManagementPort(Environment environment) {
        return request -> {
            if (!"/actuator/prometheus".equals(request.getRequestURI())) {
                return false;
            }
            // The ports as they turned out, which is what counts when either was left to chance.
            Integer api = environment.getProperty("local.server.port", Integer.class);
            Integer management = environment.getProperty("local.management.port", Integer.class);
            return api != null && management != null && !api.equals(management) && request.getLocalPort() == management;
        };
    }

    /** The access-token decoder is also the application's JwtDecoder, so Spring Boot does not look for another. */
    @Bean
    JwtDecoder jwtDecoder(AccessTokens accessTokens) {
        return accessTokens.decoder();
    }

    private static AbstractAuthenticationToken authenticate(Jwt jwt) {
        CurrentUser user = AccessTokens.currentUser(jwt);
        List<SimpleGrantedAuthority> authorities = user.roles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
        return new SignedIn(user, AccessTokens.isBanned(jwt), authorities);
    }

    /** A request that carried a valid access token. Its principal is the {@link CurrentUser}. */
    private static final class SignedIn extends AbstractAuthenticationToken {

        private final CurrentUser user;
        private final boolean banned;

        SignedIn(CurrentUser user, boolean banned, Collection<? extends GrantedAuthority> authorities) {
            super(authorities);
            this.user = user;
            this.banned = banned;
            setAuthenticated(true);
        }

        @Override
        public Object getPrincipal() {
            return user;
        }

        @Override
        public Object getCredentials() {
            return "";
        }

        @Override
        public String getName() {
            return user.userId().toString();
        }
    }

    /**
     * Refuses a banned account everything but {@link #OPEN_TO_BANNED} and what is public anyway.
     * The refusal carries a code of its own, so the app can show the ban and not a plain error.
     */
    private static final class BannedAccountFilter extends OncePerRequestFilter {

        private final HandlerExceptionResolver exceptionResolver;

        BannedAccountFilter(HandlerExceptionResolver exceptionResolver) {
            this.exceptionResolver = exceptionResolver;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof SignedIn signedIn && signedIn.banned && !openToBanned(request)) {
                exceptionResolver.resolveException(
                        request,
                        response,
                        null,
                        new ApiException(
                                HttpStatus.FORBIDDEN, "account_banned", "This account is banned. You can appeal in the app."));
                return;
            }
            chain.doFilter(request, response);
        }

        private static boolean openToBanned(HttpServletRequest request) {
            String path = request.getRequestURI();
            for (String open : OPEN_TO_BANNED) {
                if (path.equals(open) || path.startsWith(open + "/")) {
                    return true;
                }
            }
            for (String open : PUBLIC) {
                boolean subtree = open.endsWith("/**");
                String prefix = subtree ? open.substring(0, open.length() - 3) : open;
                if (path.equals(prefix) || (subtree && path.startsWith(prefix + "/"))) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Adds the user and the auth session to the log keys of a signed-in request. The request filter clears them. */
    private static final class SignedInLogContextFilter extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user) {
                MDC.put(LogKeys.USER_ID, user.userId().toString());
                MDC.put(LogKeys.SESSION_ID, user.sessionId().toString());
            }
            chain.doFilter(request, response);
        }
    }
}

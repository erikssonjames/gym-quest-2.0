package com.gymquest.identity.session;

import com.gymquest.identity.CurrentUser;
import com.gymquest.identity.Role;
import com.gymquest.platform.LogKeys;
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
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Who may call what. Everything needs a valid access token unless it is listed as public here;
 * /api/v1/admin additionally needs the admin role.
 */
@Configuration
class SecurityConfig {

    private static final String[] PUBLIC = {
        "/api/v1/meta", "/api/v1/auth/**", "/actuator/health", "/actuator/health/**", "/actuator/info", "/v3/api-docs",
        "/v3/api-docs/**", "/error",
    };

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AccessTokens accessTokens,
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
                        .requestMatchers("/api/v1/admin/**")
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
                .build();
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
        return new SignedIn(user, authorities);
    }

    /** A request that carried a valid access token. Its principal is the {@link CurrentUser}. */
    private static final class SignedIn extends AbstractAuthenticationToken {

        private final CurrentUser user;

        SignedIn(CurrentUser user, Collection<? extends GrantedAuthority> authorities) {
            super(authorities);
            this.user = user;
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

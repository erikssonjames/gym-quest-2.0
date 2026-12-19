package com.heroweight.platform.web;

import com.heroweight.platform.LogKeys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Tags every log line of a request with the ids that identify it, and writes one line when it completes.
 * The user and auth-session keys are added by authentication once a request is signed in.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class LogContextFilter extends OncePerRequestFilter {

    static final String REQUEST_ID_HEADER = "X-Request-Id";
    static final String CLIENT_SESSION_ID_HEADER = "X-Client-Session-Id";
    static final String APP_VERSION_HEADER = "X-App-Version";
    static final String PLATFORM_HEADER = "X-Platform";

    private static final Logger log = LoggerFactory.getLogger(LogContextFilter.class);

    // Header values end up in logs, so only short, plain tokens are accepted.
    private static final Pattern SAFE_TOKEN = Pattern.compile("[A-Za-z0-9._+-]{1,64}");
    private static final Set<String> PLATFORMS = Set.of("ios", "android", "web");
    private static final List<String> KEYS = List.of(
            LogKeys.REQUEST_ID, LogKeys.CLIENT_SESSION_ID, LogKeys.APP_VERSION, LogKeys.PLATFORM,
            LogKeys.SESSION_ID, LogKeys.USER_ID);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Health probes arrive every few seconds and would drown the log.
        return request.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = safeToken(request.getHeader(REQUEST_ID_HEADER));
        if (requestId == null) {
            requestId = UUID.randomUUID().toString();
        }
        String platform = request.getHeader(PLATFORM_HEADER);

        MDC.put(LogKeys.REQUEST_ID, requestId);
        putIfPresent(LogKeys.CLIENT_SESSION_ID, safeToken(request.getHeader(CLIENT_SESSION_ID_HEADER)));
        putIfPresent(LogKeys.APP_VERSION, safeToken(request.getHeader(APP_VERSION_HEADER)));
        putIfPresent(LogKeys.PLATFORM, platform != null && PLATFORMS.contains(platform) ? platform : null);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        long startedAt = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            log.atInfo()
                    .addKeyValue("method", request.getMethod())
                    .addKeyValue("path", request.getRequestURI())
                    .addKeyValue("status", response.getStatus())
                    .addKeyValue("durationMs", (System.nanoTime() - startedAt) / 1_000_000)
                    .log("request completed");
            KEYS.forEach(MDC::remove);
        }
    }

    private static String safeToken(String value) {
        return value != null && SAFE_TOKEN.matcher(value).matches() ? value : null;
    }

    private static void putIfPresent(String key, String value) {
        if (value != null) {
            MDC.put(key, value);
        }
    }
}

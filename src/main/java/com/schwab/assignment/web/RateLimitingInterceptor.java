package com.schwab.assignment.web;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.schwab.assignment.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/**
 * Simple per-client fixed-window rate limiter to protect API endpoints.
 */
@Component
public class RateLimitingInterceptor implements HandlerInterceptor {

    private static final Set<String> EXCLUDED_PREFIXES = Set.of(
            "/actuator",
            "/swagger-ui",
            "/v3/api-docs"
    );

    private final boolean enabled;
    private final int requestsPerWindow;
    private final long windowSeconds;
    private final boolean trustForwardedFor;
    private final Clock clock;
    private final Cache<String, WindowCounter> counters;

    public RateLimitingInterceptor(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.requests-per-window:120}") int requestsPerWindow,
            @Value("${app.rate-limit.window-seconds:60}") long windowSeconds,
            @Value("${app.rate-limit.trust-forwarded-for:false}") boolean trustForwardedFor
    ) {
        this.enabled = enabled;
        this.requestsPerWindow = requestsPerWindow;
        this.windowSeconds = windowSeconds;
        this.trustForwardedFor = trustForwardedFor;
        this.clock = Clock.systemUTC();

        this.counters = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(windowSeconds * 2, 60)))
                .maximumSize(100_000)
                .build();
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {

        if (!enabled || isExcluded(request.getRequestURI())) {
            return true;
        }

        String clientKey = resolveClientKey(request);

        WindowCounter counter =
                counters.get(clientKey,
                        ignored -> WindowCounter.create(windowSeconds, clock));

        if (counter.incrementAndCheckExceeded(requestsPerWindow, windowSeconds, clock)) {
            throw new TooManyRequestsException("Rate limit exceeded. Please retry later.");
        }

        return true;
    }

    private boolean isExcluded(String uri) {
        return EXCLUDED_PREFIXES.stream().anyMatch(uri::startsWith);
    }

    private String resolveClientKey(HttpServletRequest request) {

        if (!trustForwardedFor) {
            return request.getRemoteAddr();
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");

        if (forwardedFor != null && !forwardedFor.isBlank()) {
            int comma = forwardedFor.indexOf(',');
            return comma >= 0
                    ? forwardedFor.substring(0, comma).trim()
                    : forwardedFor.trim();
        }

        return request.getRemoteAddr();
    }

    private static final class WindowCounter {

        private Instant windowStart;
        private int requestCount;

        private WindowCounter(Instant windowStart) {
            this.windowStart = windowStart;
        }

        private static WindowCounter create(long windowSeconds, Clock clock) {
            return new WindowCounter(Instant.now(clock).minusSeconds(windowSeconds));
        }

        private synchronized boolean incrementAndCheckExceeded(
                int maxRequests,
                long windowSeconds,
                Clock clock) {

            Instant now = Instant.now(clock);

            if (now.isAfter(windowStart.plusSeconds(windowSeconds))) {
                windowStart = now;
                requestCount = 0;
            }

            requestCount++;

            return requestCount > maxRequests;
        }
    }
}

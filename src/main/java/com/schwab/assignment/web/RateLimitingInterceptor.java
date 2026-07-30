package com.schwab.assignment.web;

import com.schwab.assignment.config.AppRateLimitProperties;
import com.schwab.assignment.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Clock;
import java.util.Set;

/**
 * Redis-backed fixed-window rate limiter to protect API endpoints across instances.
 */
@Component
public class RateLimitingInterceptor implements HandlerInterceptor {

    private static final Set<String> EXCLUDED_PREFIXES = Set.of(
            "/actuator",
            "/swagger-ui",
            "/v3/api-docs"
    );

    private final AppRateLimitProperties properties;
    private final StringRedisTemplate redisTemplate;
    private final Clock clock;

    public RateLimitingInterceptor(
            AppRateLimitProperties properties,
            StringRedisTemplate redisTemplate
    ) {
        this.properties = properties;
        this.redisTemplate = redisTemplate;
        this.clock = Clock.systemUTC();
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {

        if (!properties.enabled() || isExcluded(request.getRequestURI())) {
            return true;
        }

        String clientKey = resolveClientKey(request);
        long windowSeconds = Math.max(properties.windowSeconds(), 1);
        long currentWindow = clock.instant().getEpochSecond() / windowSeconds;
        String redisKey = "rate-limit:" + clientKey + ":" + currentWindow;

        Long requestCount = redisTemplate.opsForValue().increment(redisKey);
        if (requestCount != null && requestCount == 1L) {
            redisTemplate.expire(redisKey, java.time.Duration.ofSeconds(windowSeconds + 1));
        }

        if (requestCount != null && requestCount > properties.requestsPerWindow()) {
            throw new TooManyRequestsException("Rate limit exceeded. Please retry later.");
        }

        return true;
    }

    private boolean isExcluded(String uri) {
        return EXCLUDED_PREFIXES.stream().anyMatch(uri::startsWith);
    }

    private String resolveClientKey(HttpServletRequest request) {

        if (!properties.trustForwardedFor()) {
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
}

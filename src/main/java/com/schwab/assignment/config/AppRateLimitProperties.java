package com.schwab.assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Rate-limiting settings for inbound requests.
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public record AppRateLimitProperties(
        boolean enabled,
        int requestsPerWindow,
        long windowSeconds,
        boolean trustForwardedFor
) {
}

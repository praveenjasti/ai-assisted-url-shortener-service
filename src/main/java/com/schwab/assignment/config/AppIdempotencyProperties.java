package com.schwab.assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Idempotency settings for write APIs.
 */
@ConfigurationProperties(prefix = "app.idempotency")
public record AppIdempotencyProperties(
        boolean enabled,
        long ttlSeconds,
        long lockSeconds,
        long waitTimeoutMillis
) {
}

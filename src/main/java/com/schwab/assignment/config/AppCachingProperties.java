package com.schwab.assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Caching settings for application-level caches.
 */
@ConfigurationProperties(prefix = "app.cache")
public record AppCachingProperties(
        long analyticsTtlSeconds,
        long urlLookupTtlSeconds,
        boolean clearOnStartup
) {
}

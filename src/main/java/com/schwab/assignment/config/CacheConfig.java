package com.schwab.assignment.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Cache manager configuration for lightweight in-memory caching.
 */
@Configuration
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(AppCachingProperties properties) {

        CaffeineCacheManager cacheManager =
                new CaffeineCacheManager(
                        "urls",
                        "analytics",
                        "idempotency");

        cacheManager.setCaffeine(
                Caffeine.newBuilder()
                        .recordStats()
                        .expireAfterWrite(Duration.ofSeconds(properties.analyticsTtlSeconds()))
                        .maximumSize(properties.maxEntries()));

        return cacheManager;
    }
}
package com.schwab.assignment.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;
import com.schwab.assignment.service.UrlLookupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;
import java.util.Map;

@Configuration
public class CacheConfig {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    @Bean
    public CacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            AppCachingProperties properties,
            ObjectMapper objectMapper) {

        RedisCacheConfiguration baseConfiguration = RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues();

        Jackson2JsonRedisSerializer<UrlAnalyticsResponse> analyticsSerializer =
                new Jackson2JsonRedisSerializer<>(UrlAnalyticsResponse.class);
        analyticsSerializer.setObjectMapper(objectMapper);

        Jackson2JsonRedisSerializer<UrlLookupService.UrlLookup> urlLookupSerializer =
                new Jackson2JsonRedisSerializer<>(UrlLookupService.UrlLookup.class);
        urlLookupSerializer.setObjectMapper(objectMapper);

        RedisCacheConfiguration analyticsConfiguration = baseConfiguration
                .entryTtl(ttl(properties.analyticsTtlSeconds()))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(analyticsSerializer));

        RedisCacheConfiguration urlsConfiguration = baseConfiguration
                .entryTtl(ttl(properties.urlLookupTtlSeconds()))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(urlLookupSerializer));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(analyticsConfiguration)
                .withInitialCacheConfigurations(Map.of(
                        "analytics", analyticsConfiguration,
                        "urls", urlsConfiguration
                ))
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.cache", name = "clear-on-startup", havingValue = "true")
    public ApplicationRunner clearCachesOnStartup(CacheManager cacheManager) {
        return arguments -> {
            clearCache(cacheManager, "analytics");
            clearCache(cacheManager, "urls");
        };
    }

    private Duration ttl(long seconds) {
        return Duration.ofSeconds(Math.max(seconds, 1));
    }

    private void clearCache(CacheManager cacheManager, String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            log.warn("Cache '{}' is not configured; skipping startup clear.", cacheName);
            return;
        }
        cache.clear();
        log.info("Cleared '{}' cache on startup.", cacheName);
    }
}
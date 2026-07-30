package com.schwab.assignment.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;
import java.util.Map;

@Configuration
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            AppCachingProperties properties) {

        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();

        mapper.activateDefaultTyping(
                mapper.getPolymorphicTypeValidator(),
                ObjectMapper.DefaultTyping.NON_FINAL
        );

        GenericJackson2JsonRedisSerializer serializer =
                new GenericJackson2JsonRedisSerializer(mapper);

        RedisCacheConfiguration baseConfiguration = RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues()
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(serializer));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(baseConfiguration.entryTtl(ttl(properties.analyticsTtlSeconds())))
                .withInitialCacheConfigurations(Map.of(
                        "analytics", baseConfiguration.entryTtl(ttl(properties.analyticsTtlSeconds())),
                        "urls", baseConfiguration.entryTtl(ttl(properties.urlLookupTtlSeconds()))
                ))
                .build();
    }

    private Duration ttl(long seconds) {
        return Duration.ofSeconds(Math.max(seconds, 1));
    }
}
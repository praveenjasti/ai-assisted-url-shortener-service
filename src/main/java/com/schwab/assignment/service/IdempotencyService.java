package com.schwab.assignment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.schwab.assignment.config.AppIdempotencyProperties;
import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.exception.ConflictException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Handles idempotent behavior for create requests based on an Idempotency-Key header.
 */
@Service
public class IdempotencyService {

    private static final String RESPONSE_KEY_PREFIX = "idempotency:response:";
    private static final String LOCK_KEY_PREFIX = "idempotency:lock:";
    private final AppIdempotencyProperties idempotencyProperties;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private static final String HASH_ALGORITHM = "SHA-256";

    public IdempotencyService(
            AppIdempotencyProperties idempotencyProperties,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.idempotencyProperties = idempotencyProperties;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public CreateShortUrlResponse execute(
            String idempotencyKey,
            CreateShortUrlRequest request,
            Supplier<CreateShortUrlResponse> operation
    ) {
        if (!idempotencyProperties.enabled() || idempotencyKey == null || idempotencyKey.isBlank()) {
            return operation.get();
        }

        String normalizedKey = idempotencyKey.strip();
        String requestFingerprint = fingerprint(request);

        String responseKey = RESPONSE_KEY_PREFIX + normalizedKey;
        String lockKey = LOCK_KEY_PREFIX + normalizedKey;

        CachedResponse existingResponse = readCachedResponse(responseKey);
        if (existingResponse != null) {
            return validateFingerprint(existingResponse, requestFingerprint).response();
        }

        boolean lockAcquired = Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(
                        lockKey,
                        requestFingerprint,
                        Duration.ofSeconds(Math.max(idempotencyProperties.lockSeconds(), 5))));

        if (!lockAcquired) {
            return waitForInFlightResponse(responseKey, requestFingerprint);
        }

        try {
            existingResponse = readCachedResponse(responseKey);
            if (existingResponse != null) {
                return validateFingerprint(existingResponse, requestFingerprint).response();
            }

            CreateShortUrlResponse created = Objects.requireNonNull(operation.get(), "operation response");

            CachedResponse cachedResponse = new CachedResponse(requestFingerprint, created);
            storeResponse(responseKey, cachedResponse);

            return created;

        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    private String fingerprint(CreateShortUrlRequest request) {

        String normalizedPayload =
                (request.originalUrl() == null ? "" : request.originalUrl().strip())
                        + '|'
                        + (request.expiryDays() == null ? "" : request.expiryDays());

        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);

            byte[] hash = digest.digest(normalizedPayload.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm not available", exception);
        }
    }

    private CreateShortUrlResponse waitForInFlightResponse(
            String responseKey,
            String requestFingerprint) {

        long timeoutMillis = Math.max(idempotencyProperties.waitTimeoutMillis(), 200);
        long deadline = System.currentTimeMillis() + timeoutMillis;

        while (System.currentTimeMillis() < deadline) {
            CachedResponse cachedResponse = readCachedResponse(responseKey);
            if (cachedResponse != null) {
                return validateFingerprint(cachedResponse, requestFingerprint).response();
            }

            try {
                Thread.sleep(50L);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for idempotent response.", exception);
            }
        }

        throw new ConflictException("Idempotent request is in progress. Retry later.");
    }

    private CachedResponse validateFingerprint(CachedResponse response, String requestFingerprint) {
        if (!response.requestFingerprint().equals(requestFingerprint)) {
            throw new ConflictException("Idempotency-Key has already been used with a different request payload");
        }
        return response;
    }

    private CachedResponse readCachedResponse(String key) {

        String serialized = redisTemplate.opsForValue().get(key);
        if (serialized == null || serialized.isBlank()) {
            return null;
        }

        try {
            return objectMapper.readValue(serialized, CachedResponse.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Invalid idempotency payload in Redis.", exception);
        }
    }

    private void storeResponse(String key, CachedResponse response) {

        try {
            redisTemplate.opsForValue().set(
                    key,
                    objectMapper.writeValueAsString(response),
                    Duration.ofSeconds(Math.max(idempotencyProperties.ttlSeconds(), 60)));

        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize idempotency response.", exception);
        }
    }

    private record CachedResponse(String requestFingerprint, CreateShortUrlResponse response) {
    }
}

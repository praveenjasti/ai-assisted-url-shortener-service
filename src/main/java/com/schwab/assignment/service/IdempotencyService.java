package com.schwab.assignment.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.schwab.assignment.config.AppIdempotencyProperties;
import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.exception.ConflictException;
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

    private final AppIdempotencyProperties idempotencyProperties;
    private final Cache<String, CachedResponse> responses;
    private static final String HASH_ALGORITHM = "SHA-256";

    public IdempotencyService(AppIdempotencyProperties idempotencyProperties) {
        this.idempotencyProperties = idempotencyProperties;
        this.responses = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(idempotencyProperties.ttlSeconds(), 60)))
                .maximumSize(Math.max(idempotencyProperties.maxEntries(), 1_000))
                .build();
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
        CachedResponse response = responses.asMap().compute(normalizedKey, (key, existing) -> {
            if (existing == null) {
                CreateShortUrlResponse created = Objects.requireNonNull(operation.get(), "operation response");
                return new CachedResponse(requestFingerprint, created);
            }
            if (!existing.requestFingerprint().equals(requestFingerprint)) {
                throw new ConflictException("Idempotency-Key has already been used with a different request payload");
            }
            return existing;
        });
        return response.response();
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

    private record CachedResponse(String requestFingerprint, CreateShortUrlResponse response) {
    }
}

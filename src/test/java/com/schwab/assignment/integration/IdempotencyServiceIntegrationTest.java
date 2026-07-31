package com.schwab.assignment.integration;

import com.schwab.assignment.PostgresContainerSupport;
import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.exception.ConflictException;
import com.schwab.assignment.service.IdempotencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "app.cache.clear-on-startup=false")
@ActiveProfiles("test")
@Tag("integration")
class IdempotencyServiceIntegrationTest extends PostgresContainerSupport {

    @Autowired
    private IdempotencyService idempotencyService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void setUp() {
        redisTemplate.getConnectionFactory()
                .getConnection()
                .serverCommands()
                .flushAll();
    }

    @Test
    void execute_shouldReturnCachedResponseForSameKeyAndPayload() {
        AtomicInteger invocationCount = new AtomicInteger();
        Supplier<CreateShortUrlResponse> operation = () -> {
            invocationCount.incrementAndGet();
            return new CreateShortUrlResponse(1L, "abc12345", "/abc12345", Instant.parse("2026-01-01T00:00:00Z"), null);
        };

        CreateShortUrlRequest request = new CreateShortUrlRequest("https://example.com", 30);

        CreateShortUrlResponse first = idempotencyService.execute("idem-key", request, operation);
        CreateShortUrlResponse second = idempotencyService.execute("idem-key", request, operation);

        assertEquals(1, invocationCount.get());
        assertEquals(first.shortCode(), second.shortCode());
        assertEquals(first.shortUrl(), second.shortUrl());
    }

    @Test
    void execute_shouldRejectDifferentPayloadForSameKey() {
        Supplier<CreateShortUrlResponse> operation = () ->
                new CreateShortUrlResponse(1L, "abc12345", "/abc12345", Instant.parse("2026-01-01T00:00:00Z"), null);

        idempotencyService.execute("idem-key", new CreateShortUrlRequest("https://example.com", 30), operation);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> idempotencyService.execute(
                        "idem-key",
                        new CreateShortUrlRequest("https://different.com", 30),
                        operation));

        assertEquals("Idempotency-Key has already been used with a different request payload", exception.getMessage());
    }
}

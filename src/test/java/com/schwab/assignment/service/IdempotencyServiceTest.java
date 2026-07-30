package com.schwab.assignment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.schwab.assignment.config.AppIdempotencyProperties;
import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private ObjectMapper objectMapper;

    @Test
    void execute_shouldBypassWhenDisabled() {
        IdempotencyService service = new IdempotencyService(
                new AppIdempotencyProperties(false, 120, 30, 5000),
                redisTemplate,
                objectMapper);

        AtomicInteger invocationCount = new AtomicInteger();
        Supplier<CreateShortUrlResponse> operation = () -> {
            int current = invocationCount.incrementAndGet();
            return new CreateShortUrlResponse((long) current, "code" + current, "/code" + current, Instant.now(), null);
        };

        service.execute("idem-key", new CreateShortUrlRequest("https://example.com", 30), operation);
        service.execute("idem-key", new CreateShortUrlRequest("https://example.com", 30), operation);

        assertEquals(2, invocationCount.get());
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void execute_shouldStoreResponseWhenLockAcquired() throws JsonProcessingException {
        IdempotencyService service = new IdempotencyService(
                new AppIdempotencyProperties(true, 30, 30, 5000),
                redisTemplate,
                objectMapper);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("idempotency:response:idem-key")).thenReturn(null);
        when(valueOperations.setIfAbsent(eq("idempotency:lock:idem-key"), anyString(), eq(Duration.ofSeconds(30))))
                .thenReturn(true);
        when(objectMapper.writeValueAsString(any())).thenReturn("serialized");

        CreateShortUrlResponse response = service.execute(
                "idem-key",
                new CreateShortUrlRequest("https://example.com", 30),
                () -> new CreateShortUrlResponse(1L, "abc12345", "/abc12345", Instant.parse("2026-01-01T00:00:00Z"), null));

        assertEquals("abc12345", response.shortCode());
        verify(valueOperations).set(
                "idempotency:response:idem-key",
                "serialized",
                Duration.ofSeconds(60));
        verify(redisTemplate).delete("idempotency:lock:idem-key");
    }

    @Test
    void execute_shouldThrowConflictWhenInFlightRequestNeverPublishes() {
        IdempotencyService service = new IdempotencyService(
                new AppIdempotencyProperties(true, 120, 30, 200),
                redisTemplate,
                objectMapper);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("idempotency:response:idem-key")).thenReturn(null);
        when(valueOperations.setIfAbsent(eq("idempotency:lock:idem-key"), anyString(), eq(Duration.ofSeconds(30))))
                .thenReturn(false);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> service.execute(
                        "idem-key",
                        new CreateShortUrlRequest("https://example.com", 30),
                        () -> new CreateShortUrlResponse(1L, "abc12345", "/abc12345", Instant.now(), null)));

        assertEquals("Idempotent request is in progress. Retry later.", exception.getMessage());
        verify(valueOperations, atLeast(2)).get("idempotency:response:idem-key");
    }
}

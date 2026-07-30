package com.schwab.assignment.web;

import com.schwab.assignment.config.AppRateLimitProperties;
import com.schwab.assignment.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitingInterceptorTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Test
    void preHandle_shouldAllowWhenRateLimitDisabled() {
        RateLimitingInterceptor interceptor = new RateLimitingInterceptor(
                new AppRateLimitProperties(false, 2, 60, false),
                redisTemplate);

        assertDoesNotThrow(() -> interceptor.preHandle(request, response, new Object()));
        verify(valueOperations, never()).increment(anyString());
    }

    @Test
    void preHandle_shouldAllowExcludedPaths() {
        RateLimitingInterceptor interceptor = new RateLimitingInterceptor(
                new AppRateLimitProperties(true, 2, 60, false),
                redisTemplate);
        when(request.getRequestURI()).thenReturn("/actuator/health");

        assertDoesNotThrow(() -> interceptor.preHandle(request, response, new Object()));
        verify(valueOperations, never()).increment(anyString());
    }

    @Test
    void preHandle_shouldIncrementAndExpireOnFirstRequest() {
        RateLimitingInterceptor interceptor = new RateLimitingInterceptor(
                new AppRateLimitProperties(true, 2, 60, true),
                redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(request.getRequestURI()).thenReturn("/api/v1/urls");
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.10, 198.51.100.1");
        when(valueOperations.increment(anyString())).thenReturn(1L);

        assertDoesNotThrow(() -> interceptor.preHandle(request, response, new Object()));

        verify(valueOperations).increment(anyString());
        verify(redisTemplate).expire(anyString(), any());
    }

    @Test
    void preHandle_shouldThrowWhenLimitExceeded() {
        RateLimitingInterceptor interceptor = new RateLimitingInterceptor(
                new AppRateLimitProperties(true, 2, 60, false),
                redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(request.getRequestURI()).thenReturn("/api/v1/urls");
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(valueOperations.increment(anyString())).thenReturn(3L);

        assertThrows(
                TooManyRequestsException.class,
                () -> interceptor.preHandle(request, response, new Object()));
    }
}

package com.schwab.assignment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.schwab.assignment.config.SecurityConfig;
import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;
import com.schwab.assignment.exception.ConflictException;
import com.schwab.assignment.exception.GlobalExceptionHandler;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.service.IdempotencyService;
import com.schwab.assignment.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MVC tests for REST API behavior and exception mapping.
 */
@WebMvcTest(
        value = {UrlController.class, RedirectController.class},
        properties = "app.rate-limit.enabled=false")
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class UrlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UrlService urlService;

    @MockitoBean
    private IdempotencyService idempotencyService;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    @Test
    void createShortUrl_shouldReturnCreatedResponse() throws Exception {
        // Arrange
        CreateShortUrlResponse response = new CreateShortUrlResponse(
                1L,
                "abc12345",
                "/abc12345",
                Instant.parse("2026-01-01T00:00:00Z"),
                null
        );
        when(idempotencyService.execute(eq("idem-123"), any(CreateShortUrlRequest.class), any())).thenReturn(response);

        // Act + Assert
        mockMvc.perform(post("/api/v1/urls")
                        .header("Idempotency-Key", "idem-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RequestBody("https://www.schwab.com", 30))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/abc12345")))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.shortCode").value("abc12345"))
                .andExpect(jsonPath("$.shortUrl", endsWith("/abc12345")));
    }

    @Test
    void createShortUrl_invalidPayloadShouldReturnBadRequest() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RequestBody("", -1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.details", hasItem("originalUrl: originalUrl is required")))
                .andExpect(jsonPath("$.details", hasItem("expiryDays: expiryDays must be >= 0")));
    }

    @Test
    void createShortUrl_malformedJsonShouldReturnBadRequest() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is malformed"));
    }

    @Test
    void createShortUrl_conflictShouldReturnConflictResponse() throws Exception {
        // Arrange
        when(idempotencyService.execute(any(), any(), any()))
                .thenThrow(new ConflictException("Idempotency conflict"));

        // Act + Assert
        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RequestBody("https://www.schwab.com", 30))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Idempotency conflict"));
    }

    @Test
    void getAnalytics_shouldReturnAnalyticsPayload() throws Exception {
        // Arrange
        UrlAnalyticsResponse analyticsResponse = new UrlAnalyticsResponse(
                "https://www.schwab.com",
                4L,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:30:00Z"),
                null,
                true);
        when(urlService.getAnalytics("abc12345")).thenReturn(analyticsResponse);

        // Act + Assert
        mockMvc.perform(get("/api/v1/urls/abc12345/analytics")
                        .with(httpBasic("admin", "changeit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalUrl").value("https://www.schwab.com"))
                .andExpect(jsonPath("$.clickCount").value(4))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void getAnalytics_notFoundShouldReturnErrorPayload() throws Exception {
        // Arrange
        when(urlService.getAnalytics("missing01")).thenThrow(new NotFoundException("Short URL not found."));

        // Act + Assert
        mockMvc.perform(get("/api/v1/urls/missing01/analytics")
                        .with(httpBasic("admin", "changeit")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Short URL not found."));
    }

    @Test
    void delete_shouldReturnNoContent() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/v1/urls/abc12345")
                        .with(httpBasic("admin", "changeit")))
                .andExpect(status().isNoContent());

        verify(urlService).delete("abc12345");
    }

    @Test
    void delete_shouldRequireAuthentication() throws Exception {
        mockMvc.perform(delete("/api/v1/urls/abc12345"))
                .andExpect(status().isUnauthorized());
    }

    private record RequestBody(String originalUrl, Integer expiryDays) {
    }
}

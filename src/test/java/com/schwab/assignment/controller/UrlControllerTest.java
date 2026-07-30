package com.schwab.assignment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.schwab.assignment.config.SecurityConfig;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.exception.GlobalExceptionHandler;
import com.schwab.assignment.exception.GoneException;
import com.schwab.assignment.service.IdempotencyService;
import com.schwab.assignment.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MVC tests for REST API behavior and exception mapping.
 */
@WebMvcTest({UrlController.class, RedirectController.class})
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

    @Test
    void createShortUrl_shouldReturnCreatedResponse() throws Exception {
        CreateShortUrlResponse response = new CreateShortUrlResponse(
                1L,
                "abc12345",
                "/abc12345",
                Instant.parse("2026-01-01T00:00:00Z"),
                null
        );
        when(urlService.create(any())).thenReturn(response);
        when(idempotencyService.execute(any(), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RequestBody("https://www.schwab.com", 30))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/abc12345")))
                .andExpect(jsonPath("$.shortCode").value("abc12345"));
    }

    @Test
    void createShortUrl_invalidPayloadShouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RequestBody("", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.details[0]").value("originalUrl: originalUrl is required"));
    }

    @Test
    void redirect_expiredShortUrlShouldReturnGone() throws Exception {
        when(urlService.resolve("expired1")).thenThrow(new GoneException("Short URL expired"));

        mockMvc.perform(get("/expired1"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("Short URL expired"));
    }

    private record RequestBody(String originalUrl, Integer expiryDays) {
    }
}

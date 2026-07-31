package com.schwab.assignment.e2e;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.schwab.assignment.PostgresContainerSupport;
import com.schwab.assignment.exception.ApiErrorResponse;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test covering the primary user flow against a running application instance.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.idempotency.enabled=true",
        "app.rate-limit.enabled=true",
        "app.rate-limit.requests-per-window=10",
        "app.rate-limit.window-seconds=60",
        "app.rate-limit.trust-forwarded-for=true",
        "app.cache.clear-on-startup=false",
        "app.security.admin-username=admin",
        "app.security.admin-password=changeit"
})
@ActiveProfiles("test")
@Tag("integration")
class UrlShortenerServiceE2ETest extends PostgresContainerSupport {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private HttpClient httpClient;
    private String baseUrl;
    private String clientIp;

    @BeforeEach
    void setUp() {
        httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        baseUrl = "http://localhost:" + port;
        clientIp = "198.51.100." + (ThreadLocalRandom.current().nextInt(200) + 1);
    }

    @Test
    void shouldSupportCreateRedirectAnalyticsAndDeleteFlow() throws Exception {
        CreateShortUrlResponse created = createShortUrl("https://www.schwab.com", 30);

        assertNotNull(created.id());
        assertNotNull(created.shortCode());
        assertTrue(created.shortUrl().endsWith("/" + created.shortCode()));

        HttpResponse<String> redirectResponse = send(requestBuilder("/" + created.shortCode())
                .GET()
                .build());
        assertEquals(HttpStatus.FOUND.value(), redirectResponse.statusCode());
        assertEquals("https://www.schwab.com", redirectResponse.headers().firstValue(HttpHeaders.LOCATION).orElseThrow());

        UrlAnalyticsResponse analytics = readBody(send(requestBuilder("/api/v1/urls/" + created.shortCode() + "/analytics")
                .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                .GET()
                .build()), UrlAnalyticsResponse.class);
        assertEquals("https://www.schwab.com", analytics.originalUrl());
        assertEquals(1L, analytics.clickCount());
        assertNotNull(analytics.createdAt());

        HttpResponse<String> deleteResponse = send(requestBuilder("/api/v1/urls/" + created.shortCode())
                .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                .DELETE()
                .build());
        assertEquals(HttpStatus.NO_CONTENT.value(), deleteResponse.statusCode());

        HttpResponse<String> deletedAnalyticsResponse = send(requestBuilder("/api/v1/urls/" + created.shortCode() + "/analytics")
                .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                .GET()
                .build());
        assertEquals(HttpStatus.NOT_FOUND.value(), deletedAnalyticsResponse.statusCode());
    }

    @Test
    void shouldSupportIdempotentCreateWithSameKeyAndPayload() throws Exception {
        HttpResponse<String> first = createShortUrlRaw("https://www.schwab.com", 30, "idem-key-123");
        HttpResponse<String> second = createShortUrlRaw("https://www.schwab.com", 30, "idem-key-123");

        assertEquals(HttpStatus.CREATED.value(), first.statusCode());
        assertEquals(HttpStatus.CREATED.value(), second.statusCode());

        CreateShortUrlResponse firstResponse = readBody(first, CreateShortUrlResponse.class);
        CreateShortUrlResponse secondResponse = readBody(second, CreateShortUrlResponse.class);
        assertEquals(firstResponse.shortCode(), secondResponse.shortCode());
        assertEquals(firstResponse.shortUrl(), secondResponse.shortUrl());
    }

    @Test
    void shouldRejectIdempotentCreateWithDifferentPayloadForSameKey() throws Exception {
        HttpResponse<String> first = createShortUrlRaw("https://www.schwab.com", 30, "idem-key-conflict");
        HttpResponse<String> second = createShortUrlRaw("https://www.example.com", 30, "idem-key-conflict");

        assertEquals(HttpStatus.CREATED.value(), first.statusCode());
        assertEquals(HttpStatus.CONFLICT.value(), second.statusCode());
    }

    @Test
    void shouldReturnTooManyRequestsWhenRateLimitExceeded() throws Exception {
        HttpResponse<String> finalResponse = null;
        for (int attempt = 0; attempt < 12; attempt++) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/missing-" + attempt))
                    .header("X-Forwarded-For", "203.0.113.10")
                    .GET()
                    .build();
            finalResponse = send(request);
        }
        assertNotNull(finalResponse);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), finalResponse.statusCode());
    }

    @Test
    void shouldReturnValidationErrorPayloadForInvalidCreateRequest() throws Exception {
        HttpResponse<String> response = createShortUrlRaw("   ", -1, null);

        assertEquals(HttpStatus.BAD_REQUEST.value(), response.statusCode());
        ApiErrorResponse error = readBody(response, ApiErrorResponse.class);
        assertEquals(400, error.status());
        assertEquals("Validation failed", error.message());
        assertTrue(error.details().contains("originalUrl: originalUrl is required"));
        assertTrue(error.details().contains("expiryDays: expiryDays must be >= 0"));
    }

    @Test
    void shouldReturnMalformedBodyErrorPayload() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/v1/urls"))
                .header("X-Forwarded-For", clientIp)
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"originalUrl\":"))
                .build();

        HttpResponse<String> response = send(request);

        assertEquals(HttpStatus.BAD_REQUEST.value(), response.statusCode());
        ApiErrorResponse error = readBody(response, ApiErrorResponse.class);
        assertEquals(400, error.status());
        assertEquals("Request body is malformed", error.message());
    }

    @Test
    void shouldReturnNotFoundErrorPayloadForMissingAnalytics() throws Exception {
        HttpResponse<String> response = send(requestBuilder("/api/v1/urls/doesNotExist/analytics")
                .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                .GET()
                .build());

        assertEquals(HttpStatus.NOT_FOUND.value(), response.statusCode());
        ApiErrorResponse error = readBody(response, ApiErrorResponse.class);
        assertEquals(404, error.status());
        assertEquals("Short URL not found.", error.message());
    }

    private CreateShortUrlResponse createShortUrl(String originalUrl, Integer expiryDays) throws Exception {
        HttpResponse<String> response = createShortUrlRaw(originalUrl, expiryDays, null);
        assertEquals(HttpStatus.CREATED.value(), response.statusCode());
        return readBody(response, CreateShortUrlResponse.class);
    }

    private HttpResponse<String> createShortUrlRaw(String originalUrl, Integer expiryDays, String idempotencyKey) throws Exception {
        HttpRequest.Builder builder = requestBuilder("/api/v1/urls")
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(new CreateRequest(originalUrl, expiryDays))));
        if (idempotencyKey != null) {
            builder.header("Idempotency-Key", idempotencyKey);
        }
        return send(builder.build());
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder requestBuilder(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("X-Forwarded-For", clientIp);
    }

    private String adminAuthorization() {
        String credentials = "admin:changeit";
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes());
    }

    private <T> T readBody(HttpResponse<String> response, Class<T> targetType) throws IOException {
        return objectMapper.readValue(response.body(), targetType);
    }

    private record CreateRequest(String originalUrl, Integer expiryDays) {
    }
}

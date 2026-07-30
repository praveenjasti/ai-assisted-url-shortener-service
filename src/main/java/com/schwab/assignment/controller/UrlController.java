package com.schwab.assignment.controller;

import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;
import com.schwab.assignment.exception.ApiErrorResponse;
import com.schwab.assignment.service.IdempotencyService;
import com.schwab.assignment.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Objects;

/**
 * REST controller for management operations on short URL mappings.
 */
@RestController
@RequestMapping("/api/v1/urls")
@Tag(name = "URL Management", description = "Create, inspect and logically delete short URLs")
public class UrlController {

    private static final Logger log = LoggerFactory.getLogger(UrlController.class);

    private final UrlService urlService;
    private final IdempotencyService idempotencyService;

    public UrlController(
            UrlService urlService,
            IdempotencyService idempotencyService) {

        this.urlService = Objects.requireNonNull(urlService);
        this.idempotencyService = Objects.requireNonNull(idempotencyService);
    }

    @PostMapping
    @Operation(
            summary = "Create a short URL",
            description = "Creates a short URL for the supplied original URL and returns creation metadata.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Short URL created",
                    content = @Content(schema = @Schema(implementation = CreateShortUrlResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Idempotency conflict",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<CreateShortUrlResponse> createShortUrl(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "URL creation payload",
                    required = true,
                    content = @Content(schema = @Schema(implementation = CreateShortUrlRequest.class)))
            @Valid @RequestBody CreateShortUrlRequest request,
            @Parameter(
                    description = "Optional idempotency key to safely retry create requests",
                    example = "ac6a2f7d-9d7d-4b3a-9344-9f0a5b8477a1")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        CreateShortUrlResponse response =
                idempotencyService.execute(
                        idempotencyKey,
                        request,
                        () -> urlService.create(request));

        URI location = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/{shortCode}")
                .buildAndExpand(response.shortCode())
                .toUri();
        String absoluteShortUrl = location.toString();

        CreateShortUrlResponse httpResponse = new CreateShortUrlResponse(
                response.id(),
                response.shortCode(),
                absoluteShortUrl,
                response.createdAt(),
                response.expiryAt());

        log.info("Created short URL {}", response.shortCode());

        return ResponseEntity.created(location).body(httpResponse);
    }

    @GetMapping("/{shortCode}/analytics")
    @Operation(
            summary = "Get URL analytics",
            description = "Returns click count, timestamps, expiry, and active status for an existing short URL.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Analytics returned",
                    content = @Content(schema = @Schema(implementation = UrlAnalyticsResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid short code",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Short URL not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<UrlAnalyticsResponse> getAnalytics(
            @Parameter(description = "Short code to inspect", example = "abc12345")
            @PathVariable String shortCode) {

        return ResponseEntity.ok(urlService.getAnalytics(shortCode));
    }

    @DeleteMapping("/{shortCode}")
    @Operation(
            summary = "Delete short URL",
            description = "Logically deactivates an existing short URL. Existing analytics remain preserved.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Short URL deleted"),
            @ApiResponse(responseCode = "400", description = "Invalid short code",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Short URL not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Short code to deactivate", example = "abc12345")
            @PathVariable String shortCode) {

        urlService.delete(shortCode);

        log.info("Deleted short URL {}", shortCode);

        return ResponseEntity.noContent().build();
    }
}

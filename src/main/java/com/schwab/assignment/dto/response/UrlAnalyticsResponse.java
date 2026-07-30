package com.schwab.assignment.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Analytics information for a short URL.
 */
public record UrlAnalyticsResponse(

        @Schema(
                description = "Original destination URL",
                example = "https://www.schwab.com"
        )
        String originalUrl,

        @Schema(
                description = "Number of successful redirects",
                example = "12"
        )
        long clickCount,

        @Schema(description = "Creation timestamp (UTC)")
        Instant createdAt,

        @Schema(
                description = "Most recent successful redirect timestamp (UTC)",
                nullable = true
        )
        Instant lastAccessedAt,

        @Schema(
                description = "Expiration timestamp (UTC). Null when the URL never expires.",
                nullable = true
        )
        Instant expiryAt,

        @Schema(
                description = "Whether the short URL is active",
                example = "true"
        )
        boolean active

) {
}

package com.schwab.assignment.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Response returned after creating a short URL.
 */
public record CreateShortUrlResponse(

        @Schema(description = "Unique identifier of the URL mapping", example = "1")
        Long id,

        @Schema(description = "Generated short code", example = "abc12345")
        String shortCode,

        @Schema(description = "Relative short URL path", example = "/abc12345")
        String shortUrl,

        @Schema(description = "Creation timestamp (UTC)")
        Instant createdAt,

        @Schema(
                description = "Expiration timestamp (UTC). Null when the URL never expires.",
                nullable = true
        )
        Instant expiryAt

) {
}

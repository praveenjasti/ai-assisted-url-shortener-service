package com.schwab.assignment.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

/**
 * Request payload for creating a short URL.
 */
public record CreateShortUrlRequest(

        @Schema(
                description = "Absolute URL to shorten",
                example = "https://www.schwab.com"
        )
        @NotBlank(message = "originalUrl is required")
        @Size(max = 2048, message = "originalUrl must be <= 2048 characters")
        @URL(message = "originalUrl must be a valid URL")
        String originalUrl,

        @Schema(
                description = "Number of days before the short URL expires. Use 0 or omit for no expiry.",
                example = "30",
                minimum = "0"
        )
        @PositiveOrZero(message = "expiryDays must be >= 0")
        Integer expiryDays

) {
}

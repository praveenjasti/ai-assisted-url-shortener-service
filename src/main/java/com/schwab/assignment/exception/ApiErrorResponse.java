package com.schwab.assignment.exception;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/**
 * Standard error response payload returned by the API.
 */
public record ApiErrorResponse(

        @Schema(description = "Error timestamp (UTC)")
        Instant timestamp,

        @Schema(description = "HTTP status code", example = "400")
        int status,

        @Schema(description = "HTTP reason phrase", example = "Bad Request")
        String error,

        @Schema(description = "Human-readable error message", example = "Validation failed")
        String message,

        @Schema(
                description = "Optional field-level or contextual error details",
                nullable = true
        )
        List<String> details

) {

    public ApiErrorResponse {
        details = details == null
                ? List.of()
                : List.copyOf(details);
    }
}

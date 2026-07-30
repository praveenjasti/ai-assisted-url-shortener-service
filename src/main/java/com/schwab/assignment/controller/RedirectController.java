package com.schwab.assignment.controller;

import com.schwab.assignment.exception.ApiErrorResponse;
import com.schwab.assignment.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Objects;

@RestController
@Tag(name = "Redirects", description = "Resolve short codes to original URLs")
public class RedirectController {

    private static final Logger log = LoggerFactory.getLogger(RedirectController.class);

    private final UrlService urlService;

    public RedirectController(UrlService urlService) {
        this.urlService = Objects.requireNonNull(urlService);
    }

    @GetMapping("/{shortCode}")
    @Operation(
            summary = "Redirect to original URL",
            description = "Resolves an active short code and returns an HTTP 302 redirect to the original URL.")
    @ApiResponses({
            @ApiResponse(responseCode = "302", description = "Redirect returned"),
            @ApiResponse(responseCode = "400", description = "Invalid short code",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Short URL not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "410", description = "Short URL has expired",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> redirect(
            @Parameter(description = "Short code to resolve", example = "abc12345")
            @PathVariable String shortCode) {

        String originalUrl = urlService.resolve(shortCode);

        log.debug("Redirecting shortCode={} to {}", shortCode, originalUrl);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(originalUrl))
                .build();
    }
}

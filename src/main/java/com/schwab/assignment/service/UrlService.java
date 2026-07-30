package com.schwab.assignment.service;

import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;

/**
 * Domain service contract for creating, resolving, inspecting, and deleting short URLs.
 */
public interface UrlService {

    /**
     * Creates a new short URL mapping.
     */
    CreateShortUrlResponse create(CreateShortUrlRequest request);

    /**
     * Resolves an active short code to its original URL and records access analytics.
     */
    String resolve(String shortCode);

    /**
     * Returns analytics for an active short code.
     */
    UrlAnalyticsResponse getAnalytics(String shortCode);

    /**
     * Performs a logical delete for an active short code.
     */
    void delete(String shortCode);
}

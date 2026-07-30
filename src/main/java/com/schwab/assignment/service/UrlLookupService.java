package com.schwab.assignment.service;

import com.schwab.assignment.entity.UrlMapping;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.repository.UrlMappingRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Cached lookup for redirect path reads.
 */
@Service
public class UrlLookupService {

    private final UrlMappingRepository repository;

    public UrlLookupService(UrlMappingRepository repository) {
        this.repository = repository;
    }

    @Cacheable(cacheNames = "urls", key = "#shortCode")
    public UrlLookup findActiveLookup(String shortCode) {
        UrlMapping mapping = repository.findByShortCodeAndActiveTrue(shortCode)
                .orElseThrow(() -> new NotFoundException("Short URL not found."));

        return new UrlLookup(
                mapping.getShortCode(),
                mapping.getOriginalUrl(),
                mapping.getExpiryAt());
    }

    public record UrlLookup(
            String shortCode,
            String originalUrl,
            Instant expiryAt
    ) {
    }
}

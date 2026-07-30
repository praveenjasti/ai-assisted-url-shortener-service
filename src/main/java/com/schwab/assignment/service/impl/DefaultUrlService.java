package com.schwab.assignment.service.impl;

import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;
import com.schwab.assignment.entity.UrlMapping;
import com.schwab.assignment.exception.BadRequestException;
import com.schwab.assignment.exception.GoneException;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.repository.UrlMappingRepository;
import com.schwab.assignment.service.UrlCodeGenerator;
import com.schwab.assignment.service.UrlService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;


/**
 * Default service implementation for URL creation, resolution, analytics, and logical deletion.
 *
 * <p>This service keeps HTTP concerns out of the domain layer, validates service inputs defensively,
 * and relies on JPA transactions for consistency when updating redirect analytics.</p>
 */
@Service
@Transactional(readOnly = true)
public class DefaultUrlService implements UrlService {

    private static final Logger log = LoggerFactory.getLogger(DefaultUrlService.class);

    private static final int MAX_CODE_GENERATION_ATTEMPTS = 10;
    private static final int MAX_PERSIST_RETRIES = 3;

    private final UrlMappingRepository repository;
    private final UrlCodeGenerator codeGenerator;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    private final Counter createCounter;
    private final Counter resolveCounter;
    private final Counter deleteCounter;
    private final Counter expiredCounter;

    public DefaultUrlService(
            UrlMappingRepository repository,
            MeterRegistry meterRegistry,
            Clock clock,
            UrlCodeGenerator codeGenerator) {

        this.repository = Objects.requireNonNull(repository, "repository");
        this.meterRegistry = Objects.requireNonNull(meterRegistry, "meterRegistry");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.codeGenerator = Objects.requireNonNull(codeGenerator, "codeGenerator");

        this.createCounter = meterRegistry.counter("url_shortener.create.total");
        this.resolveCounter = meterRegistry.counter("url_shortener.resolve.total");
        this.deleteCounter = meterRegistry.counter("url_shortener.delete.total");
        this.expiredCounter = meterRegistry.counter("url_shortener.resolve.expired.total");
    }

    @Override
    @Transactional
    public CreateShortUrlResponse create(CreateShortUrlRequest request) {

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            CreateShortUrlRequest validatedRequest = requireRequest(request);

            String originalUrl = requireOriginalUrl(validatedRequest);
            Instant expiryAt = calculateExpiry(validatedRequest.expiryDays());

            UrlMapping mapping = persistWithRetry(originalUrl, expiryAt);

            createCounter.increment();

            log.info("Created short URL mapping. shortCode={}", mapping.getShortCode());

            return new CreateShortUrlResponse(
                    mapping.getId(),
                    mapping.getShortCode(),
                    "/" + mapping.getShortCode(),
                    mapping.getCreatedAt(),
                    mapping.getExpiryAt());

        } finally {
            sample.stop(meterRegistry.timer("url_shortener.create.duration"));
        }
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "analytics", key = "#shortCode == null ? null : #shortCode.strip()")
    public String resolve(String shortCode) {

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            UrlMapping mapping = getActiveMapping(requireShortCode(shortCode)); // throws 404 if inactive/not found

            Instant now = Instant.now(clock);

            if (!mapping.isAccessible(now)) {
                expiredCounter.increment();
                throw new GoneException("Short URL has expired.");
            }

            mapping.recordHit(now);

            resolveCounter.increment();

            return mapping.getOriginalUrl();

        } finally {
            sample.stop(meterRegistry.timer("url_shortener.resolve.duration"));
        }
    }

    @Override
    @Cacheable(cacheNames = "analytics", key = "#shortCode == null ? null : #shortCode.strip()")
    public UrlAnalyticsResponse getAnalytics(String shortCode) {

        UrlMapping mapping = getActiveMapping(requireShortCode(shortCode));

        return new UrlAnalyticsResponse(
                mapping.getOriginalUrl(),
                mapping.getClickCount(),
                mapping.getCreatedAt(),
                mapping.getLastAccessedAt(),
                mapping.getExpiryAt(),
                mapping.isActive());
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "analytics", key = "#shortCode == null ? null : #shortCode.strip()")
    public void delete(String shortCode) {

        UrlMapping mapping = getActiveMapping(requireShortCode(shortCode));

        mapping.deactivate();

        deleteCounter.increment();

        log.info("Deactivated short URL. shortCode={}", mapping.getShortCode());
    }

    private UrlMapping persistWithRetry(String originalUrl, Instant expiryAt) {

        for (int retry = 1; retry <= MAX_PERSIST_RETRIES; retry++) {

            try {

                return repository.save(
                        UrlMapping.create(
                                generateUniqueCode(),
                                originalUrl,
                                expiryAt));

            } catch (DataIntegrityViolationException ex) {

                log.warn("Short code collision detected. Retry {}", retry);
            }
        }

        throw new IllegalStateException("Unable to create short URL after multiple retries.");
    }

    private String generateUniqueCode() {

        for (int attempt = 1; attempt <= MAX_CODE_GENERATION_ATTEMPTS; attempt++) {

            String candidate = codeGenerator.generate();

            if (!repository.existsByShortCode(candidate)) {
                return candidate;
            }
        }

        throw new IllegalStateException("Unable to generate a unique short code.");
    }

    private UrlMapping getActiveMapping(String shortCode) {

        return repository.findByShortCodeAndActiveTrue(shortCode)
                .orElseThrow(() -> new NotFoundException("Short URL not found."));
    }

    private Instant calculateExpiry(Integer expiryDays) {

        if (expiryDays == null || expiryDays <= 0) {
            return null;
        }

        return Instant.now(clock)
                .plus(Duration.ofDays(expiryDays));
    }

    private CreateShortUrlRequest requireRequest(CreateShortUrlRequest request) {

        if (request == null) {
            throw new BadRequestException("Request body is required.");
        }

        return request;
    }

    private String requireOriginalUrl(CreateShortUrlRequest request) {

        String originalUrl = request.originalUrl();

        if (originalUrl == null || originalUrl.isBlank()) {
            throw new BadRequestException("Original URL is required.");
        }

        return originalUrl.strip();
    }

    private String requireShortCode(String shortCode) {

        if (shortCode == null || shortCode.isBlank()) {
            throw new BadRequestException("Short code is required.");
        }

        return shortCode.strip();
    }
}

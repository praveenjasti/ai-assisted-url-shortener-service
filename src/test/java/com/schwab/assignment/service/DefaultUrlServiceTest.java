package com.schwab.assignment.service;

import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.dto.response.UrlAnalyticsResponse;
import com.schwab.assignment.entity.UrlMapping;
import com.schwab.assignment.exception.BadRequestException;
import com.schwab.assignment.exception.GoneException;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.repository.UrlMappingRepository;
import com.schwab.assignment.service.impl.DefaultUrlService;
import com.schwab.assignment.service.UrlLookupService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultUrlServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private UrlMappingRepository repository;

    @Mock
    private UrlCodeGenerator codeGenerator;

    @Mock
    private UrlLookupService urlLookupService;

    private DefaultUrlService service;

    @BeforeEach
    void setUp() {
        service = new DefaultUrlService(
                repository,
                urlLookupService,
                new SimpleMeterRegistry(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                codeGenerator);
    }

    @Test
    void create_shouldPersistAndReturnResponse() {
        // Arrange
        when(codeGenerator.generate()).thenReturn("abc12345");
        when(repository.existsByShortCode("abc12345")).thenReturn(false);
        when(repository.save(any(UrlMapping.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CreateShortUrlResponse response = service.create(new CreateShortUrlRequest("https://example.com", 30));

        // Assert
        assertNotNull(response);
        assertEquals("abc12345", response.shortCode());
        assertEquals("/abc12345", response.shortUrl());
        assertEquals(NOW.plusSeconds(30L * 24 * 60 * 60), response.expiryAt());
    }

    @Test
    void create_shouldTrimOriginalUrlBeforePersisting() {
        // Arrange
        when(codeGenerator.generate()).thenReturn("trim1234");
        when(repository.existsByShortCode("trim1234")).thenReturn(false);
        when(repository.save(any(UrlMapping.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        service.create(new CreateShortUrlRequest("  https://example.com/path  ", null));

        // Assert
        ArgumentCaptor<UrlMapping> captor = ArgumentCaptor.forClass(UrlMapping.class);
        verify(repository).save(captor.capture());
        assertEquals("https://example.com/path", captor.getValue().getOriginalUrl());
    }

    @Test
    void create_shouldRetryWhenGeneratedCodeAlreadyExists() {
        // Arrange
        when(codeGenerator.generate()).thenReturn("dupCode01", "fresh001");
        when(repository.existsByShortCode("dupCode01")).thenReturn(true);
        when(repository.existsByShortCode("fresh001")).thenReturn(false);
        when(repository.save(any(UrlMapping.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CreateShortUrlResponse response = service.create(new CreateShortUrlRequest("https://example.com", null));

        // Assert
        assertEquals("fresh001", response.shortCode());
        verify(codeGenerator, times(2)).generate();
    }

    @Test
    void create_shouldRetryPersistAfterUniqueConstraintCollision() {
        // Arrange
        when(codeGenerator.generate()).thenReturn("retry001", "retry002");
        when(repository.existsByShortCode(any())).thenReturn(false);
        when(repository.save(any(UrlMapping.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "duplicate key",
                        new SQLException(
                                "duplicate key value violates unique constraint uk_url_mappings_short_code",
                                "23505")))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CreateShortUrlResponse response = service.create(new CreateShortUrlRequest("https://example.com", null));

        // Assert
        assertEquals("retry002", response.shortCode());
        verify(repository, times(2)).save(any(UrlMapping.class));
    }

    @Test
    void create_shouldThrowWhenUniqueCodeCannotBeGenerated() {
        // Arrange
        when(codeGenerator.generate()).thenReturn("alwaysdup");
        when(repository.existsByShortCode("alwaysdup")).thenReturn(true);

        // Act + Assert
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.create(new CreateShortUrlRequest("https://example.com", null)));
        assertEquals("Unable to generate a unique short code.", exception.getMessage());
        verify(repository, never()).save(any());
    }

    @Test
    void resolve_shouldReturnOriginalUrlAndRecordHit() {
        // Arrange
        UrlLookupService.UrlLookup lookup =
                new UrlLookupService.UrlLookup("code0001", "https://example.com", null);
        when(urlLookupService.findActiveLookup("code0001")).thenReturn(lookup);
        when(repository.incrementRedirectStats("code0001", NOW)).thenReturn(1);

        // Act
        String resolved = service.resolve("code0001");

        // Assert
        assertEquals("https://example.com", resolved);
        verify(repository).incrementRedirectStats("code0001", NOW);
    }

    @Test
    void resolve_shouldThrowGoneForExpiredUrl() {
        // Arrange
        UrlLookupService.UrlLookup lookup =
                new UrlLookupService.UrlLookup("exp00001", "https://example.com", NOW.minusSeconds(1));
        when(urlLookupService.findActiveLookup("exp00001")).thenReturn(lookup);

        // Act + Assert
        GoneException exception = assertThrows(GoneException.class, () -> service.resolve("exp00001"));
        assertEquals("Short URL has expired.", exception.getMessage());
        verify(repository, never()).incrementRedirectStats(any(), any());
    }

    @Test
    void resolve_shouldThrowNotFoundWhenMappingMissing() {
        // Arrange
        when(urlLookupService.findActiveLookup("missing01"))
                .thenThrow(new NotFoundException("Short URL not found."));

        // Act + Assert
        assertThrows(NotFoundException.class, () -> service.resolve("missing01"));
    }

    @Test
    void create_shouldNotRetryForNonCollisionConstraintFailure() {
        // Arrange
        when(codeGenerator.generate()).thenReturn("retry001");
        when(repository.existsByShortCode(any())).thenReturn(false);
        when(repository.save(any(UrlMapping.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "connection lost",
                        new SQLException("connection failure", "08006")));

        // Act + Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> service.create(new CreateShortUrlRequest("https://example.com", null)));
        verify(repository, times(1)).save(any(UrlMapping.class));
    }

    @Test
    void getAnalytics_shouldReturnMappedFields() {
        // Arrange
        UrlMapping mapping = UrlMapping.create("ana00001", "https://example.com", null);
        mapping.recordHit(NOW.minusSeconds(10));
        when(repository.findByShortCodeAndActiveTrue("ana00001")).thenReturn(Optional.of(mapping));

        // Act
        UrlAnalyticsResponse analytics = service.getAnalytics("ana00001");

        // Assert
        assertEquals("https://example.com", analytics.originalUrl());
        assertEquals(1L, analytics.clickCount());
        assertEquals(NOW.minusSeconds(10), analytics.lastAccessedAt());
        assertTrue(analytics.active());
        assertNull(analytics.expiryAt());
    }

    @Test
    void delete_shouldDeactivateActiveMapping() {
        // Arrange
        UrlMapping mapping = UrlMapping.create("del00001", "https://example.com", null);
        when(repository.findByShortCode("del00001")).thenReturn(Optional.of(mapping));

        // Act
        service.delete("del00001");

        // Assert
        assertFalse(mapping.isActive());
    }

    @Test
    void delete_shouldBeIdempotentForAlreadyInactiveMapping() {
        // Arrange
        UrlMapping mapping = UrlMapping.create("del00002", "https://example.com", null);
        mapping.deactivate();
        when(repository.findByShortCode("del00002")).thenReturn(Optional.of(mapping));

        // Act
        service.delete("del00002");

        // Assert
        assertFalse(mapping.isActive());
    }

    @Test
    void create_shouldRejectNullRequest() {
        // Act + Assert
        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.create(null));
        assertEquals("Request body is required.", exception.getMessage());
    }

    @Test
    void create_shouldRejectBlankOriginalUrl() {
        // Act + Assert
        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> service.create(new CreateShortUrlRequest("  ", 10)));
        assertEquals("Original URL is required.", exception.getMessage());
    }

    @Test
    void resolve_shouldRejectBlankShortCode() {
        // Act + Assert
        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.resolve("  "));
        assertEquals("Short code is required.", exception.getMessage());
    }

    @Test
    void getAnalytics_shouldRejectBlankShortCode() {
        // Act + Assert
        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.getAnalytics(" "));
        assertEquals("Short code is required.", exception.getMessage());
    }

    @Test
    void delete_shouldRejectBlankShortCode() {
        // Act + Assert
        BadRequestException exception = assertThrows(BadRequestException.class, () -> service.delete(" "));
        assertEquals("Short code is required.", exception.getMessage());
    }
}

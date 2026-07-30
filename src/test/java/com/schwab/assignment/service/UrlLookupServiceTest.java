package com.schwab.assignment.service;

import com.schwab.assignment.entity.UrlMapping;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.repository.UrlMappingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlLookupServiceTest {

    @Mock
    private UrlMappingRepository repository;

    private UrlLookupService service;

    @BeforeEach
    void setUp() {
        service = new UrlLookupService(repository);
    }

    @Test
    void findActiveLookup_shouldReturnLookupForActiveCode() {
        Instant expiry = Instant.parse("2026-01-01T00:00:00Z");
        UrlMapping mapping = UrlMapping.create("abc12345", "https://example.com", expiry);
        when(repository.findByShortCodeAndActiveTrue("abc12345")).thenReturn(Optional.of(mapping));

        UrlLookupService.UrlLookup lookup = service.findActiveLookup("abc12345");

        assertEquals("abc12345", lookup.shortCode());
        assertEquals("https://example.com", lookup.originalUrl());
        assertEquals(expiry, lookup.expiryAt());
    }

    @Test
    void findActiveLookup_shouldThrowWhenCodeMissing() {
        when(repository.findByShortCodeAndActiveTrue("missing01")).thenReturn(Optional.empty());

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> service.findActiveLookup("missing01"));

        assertEquals("Short URL not found.", exception.getMessage());
    }
}

package com.schwab.assignment.service;

import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.entity.UrlMapping;
import com.schwab.assignment.exception.BadRequestException;
import com.schwab.assignment.exception.GoneException;
import com.schwab.assignment.repository.UrlMappingRepository;
import com.schwab.assignment.service.impl.DefaultUrlService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DefaultUrlServiceTest {

    private UrlMappingRepository repository;
    private DefaultUrlService service;

    @BeforeEach
    void setUp() {
        repository = mock(UrlMappingRepository.class);
        service = new DefaultUrlService(repository, new SimpleMeterRegistry(), Clock.systemUTC(), new UrlCodeGenerator());
    }

    @Test
    void create_shouldPersistAndReturnResponse() {
        when(repository.existsByShortCode(anyString())).thenReturn(false);
        UrlMapping saved = UrlMapping.create("abc12345", "https://example.com", null);
        when(repository.save(any())).thenReturn(saved);

        CreateShortUrlRequest req = new CreateShortUrlRequest("https://example.com", null);
        CreateShortUrlResponse resp = service.create(req);

        assertNotNull(resp);
        assertEquals("abc12345", resp.shortCode());
        verify(repository, times(1)).save(any());
    }

    @Test
    void resolve_shouldReturnOriginalAndIncrement() {
        UrlMapping mapping = UrlMapping.create("code1", "https://ex.com", null);
        when(repository.findByShortCodeAndActiveTrue("code1")).thenReturn(Optional.of(mapping));

        String url = service.resolve("code1");
        assertEquals("https://ex.com", url);
        assertEquals(1, mapping.getClickCount());
    }

    @Test
    void resolve_expiredShouldThrow() {
        UrlMapping mapping = UrlMapping.create("code2", "https://ex.com", Instant.now().minusSeconds(10));
        when(repository.findByShortCodeAndActiveTrue("code2")).thenReturn(Optional.of(mapping));
        GoneException ex = assertThrows(GoneException.class, () -> service.resolve("code2"));
        assertEquals("Short URL has expired.", ex.getMessage());
    }

    @Test
    void delete_shouldDeactivate() {
        UrlMapping mapping = UrlMapping.create("code3", "https://ex.com", null);
        when(repository.findByShortCodeAndActiveTrue("code3")).thenReturn(Optional.of(mapping));

        service.delete("code3");
        assertFalse(mapping.isActive());
    }

    @Test
    void create_nullRequestShouldThrowBadRequest() {
        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.create(null));
        assertEquals("Request body is required.", ex.getMessage());
    }

    @Test
    void resolve_blankShortCodeShouldThrowBadRequest() {
        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.resolve("  "));
        assertEquals("Short code is required.", ex.getMessage());
    }
}

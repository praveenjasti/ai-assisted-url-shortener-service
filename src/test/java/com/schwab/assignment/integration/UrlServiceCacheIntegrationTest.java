package com.schwab.assignment.integration;

import com.schwab.assignment.PostgresContainerSupport;
import com.schwab.assignment.dto.request.CreateShortUrlRequest;
import com.schwab.assignment.dto.response.CreateShortUrlResponse;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.repository.UrlMappingRepository;
import com.schwab.assignment.service.UrlService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "app.cache.clear-on-startup=false")
@ActiveProfiles("test")
@Tag("integration")
class UrlServiceCacheIntegrationTest extends PostgresContainerSupport {

    @Autowired
    private UrlService urlService;

    @SpyBean
    private UrlMappingRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
        clearInvocations(repository);
    }

    @Test
    void getAnalytics_shouldUseCacheAcrossRepeatedCalls() {
        // Arrange
        CreateShortUrlResponse created = urlService.create(new CreateShortUrlRequest("https://www.schwab.com", 30));
        clearInvocations(repository);

        // Act
        urlService.getAnalytics(created.shortCode());
        urlService.getAnalytics(created.shortCode());

        // Assert
        verify(repository, times(1)).findByShortCodeAndActiveTrue(created.shortCode());
    }

    @Test
    void resolve_shouldEvictAnalyticsCache() {
        // Arrange
        CreateShortUrlResponse created = urlService.create(new CreateShortUrlRequest("https://www.schwab.com", 30));
        urlService.getAnalytics(created.shortCode()); // warm cache
        clearInvocations(repository);

        // Act
        urlService.resolve(created.shortCode());
        urlService.getAnalytics(created.shortCode());

        // Assert
        verify(repository, times(2)).findByShortCodeAndActiveTrue(created.shortCode());
    }

    @Test
    void delete_shouldEvictAnalyticsCacheAndSubsequentLookupShouldFail() {
        // Arrange
        CreateShortUrlResponse created = urlService.create(new CreateShortUrlRequest("https://www.schwab.com", 30));
        urlService.getAnalytics(created.shortCode()); // warm cache
        clearInvocations(repository);

        // Act
        urlService.delete(created.shortCode());

        // Assert
        assertThrows(NotFoundException.class, () -> urlService.getAnalytics(created.shortCode()));
        verify(repository, times(1)).findByShortCode(created.shortCode());
        verify(repository, times(1)).findByShortCodeAndActiveTrue(created.shortCode());
    }
}

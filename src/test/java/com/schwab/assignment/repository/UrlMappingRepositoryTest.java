package com.schwab.assignment.repository;

import com.schwab.assignment.PostgresContainerSupport;
import com.schwab.assignment.entity.UrlMapping;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import jakarta.persistence.EntityManager;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@ActiveProfiles("test")
@Tag("integration")
class UrlMappingRepositoryTest extends PostgresContainerSupport {

    @Autowired
    private UrlMappingRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void findByShortCodeAndActiveTrue_shouldReturnActiveMapping() {
        // Arrange
        UrlMapping saved = repository.saveAndFlush(UrlMapping.create("active01", "https://example.com", null));

        // Act
        UrlMapping result = repository.findByShortCodeAndActiveTrue("active01").orElseThrow();

        // Assert
        assertEquals(saved.getId(), result.getId());
        assertEquals("https://example.com", result.getOriginalUrl());
    }

    @Test
    void findByShortCodeAndActiveTrue_shouldIgnoreInactiveMapping() {
        // Arrange
        UrlMapping saved = repository.saveAndFlush(UrlMapping.create("inactive1", "https://example.com", null));
        saved.deactivate();
        repository.saveAndFlush(saved);

        // Act + Assert
        assertTrue(repository.findByShortCodeAndActiveTrue("inactive1").isEmpty());
    }

    @Test
    void existsByShortCode_shouldReturnTrueWhenCodeExists() {
        // Arrange
        repository.saveAndFlush(UrlMapping.create("exists001", "https://example.com", null));

        // Act
        boolean exists = repository.existsByShortCode("exists001");

        // Assert
        assertTrue(exists);
    }

    @Test
    void saveAndFlush_shouldFailForDuplicateShortCode() {
        // Arrange
        repository.saveAndFlush(UrlMapping.create("dup00001", "https://example.com", null));

        // Act + Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> repository.saveAndFlush(UrlMapping.create("dup00001", "https://another.example.com", null)));
    }

    @Test
    void saveAndFlush_shouldEnforceOptimisticLockingOnStaleEntity() {
        // Arrange
        UrlMapping saved = repository.saveAndFlush(UrlMapping.create("lock0001", "https://example.com", null));
        entityManager.clear();

        UrlMapping stale = repository.findById(saved.getId()).orElseThrow();
        entityManager.detach(stale);

        UrlMapping current = repository.findById(saved.getId()).orElseThrow();
        current.recordHit(Instant.parse("2026-01-01T00:00:00Z"));
        repository.saveAndFlush(current);

        // Act + Assert
        stale.recordHit(Instant.parse("2026-01-01T00:01:00Z"));
        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () -> repository.saveAndFlush(stale));
    }

    @Test
    void recordHit_shouldPersistClickCountUpdate() {
        // Arrange
        UrlMapping saved = repository.saveAndFlush(UrlMapping.create("click001", "https://example.com", null));

        // Act
        saved.recordHit(Instant.parse("2026-01-01T00:00:00Z"));
        repository.saveAndFlush(saved);
        entityManager.clear();
        UrlMapping reloaded = repository.findById(saved.getId()).orElseThrow();

        // Assert
        assertEquals(1L, reloaded.getClickCount());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), reloaded.getLastAccessedAt());
    }
}

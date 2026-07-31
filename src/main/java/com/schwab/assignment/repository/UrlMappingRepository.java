package com.schwab.assignment.repository;

import com.schwab.assignment.entity.UrlMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

/**
 * Repository for URL mapping persistence operations.
 */
@Repository
public interface UrlMappingRepository extends JpaRepository<UrlMapping, Long> {

    /**
     * Finds an active URL mapping by its short code.
     */
    Optional<UrlMapping> findByShortCodeAndActiveTrue(String shortCode);

    /**
     * Finds a URL mapping by short code regardless of active state.
     */
    Optional<UrlMapping> findByShortCode(String shortCode);

    /**
     * Checks whether an active URL mapping already exists.
     */
    boolean existsByShortCode(String shortCode);

    /**
     * Atomically increments redirect analytics for an active mapping.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update UrlMapping u
            set u.clickCount = u.clickCount + 1,
                u.lastAccessedAt = :accessedAt
            where u.shortCode = :shortCode
              and u.active = true
            """)
    int incrementRedirectStats(
            @Param("shortCode") String shortCode,
            @Param("accessedAt") Instant accessedAt);
}
package com.schwab.assignment.repository;

import com.schwab.assignment.entity.UrlMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
     * Checks whether an active URL mapping already exists.
     */
    boolean existsByShortCode(String shortCode);
}
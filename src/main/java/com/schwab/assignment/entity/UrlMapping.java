package com.schwab.assignment.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.Hibernate;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;

/**
 * JPA entity representing a shortened URL mapping.
 */
@Entity
@Table(
        name = "url_mappings",
        indexes = {
                @Index(name = "idx_short_code_active", columnList = "short_code, active"),
                @Index(name = "idx_expiry_at", columnList = "expiry_at")
        }
)
public class UrlMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private long version;

    @NotBlank
    @Column(name = "short_code", nullable = false, unique = true, length = 64)
    private String shortCode;

    @NotBlank
    @Column(name = "original_url", nullable = false, length = 2048)
    private String originalUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expiry_at")
    private Instant expiryAt;

    @Column(name = "last_accessed_at")
    private Instant lastAccessedAt;

    @Column(name = "click_count", nullable = false)
    private long clickCount;

    @Column(nullable = false)
    private boolean active = true;

    protected UrlMapping() {
        // Required by JPA
    }

    private UrlMapping(String shortCode, String originalUrl, Instant expiryAt) {

        this.shortCode = validateShortCode(shortCode);
        this.originalUrl = validateOriginalUrl(originalUrl);
        this.expiryAt = expiryAt;
        this.clickCount = 0L;
        this.active = true;
        System.out.println("ACTIVE VALUE = " + this.active);
    }

    public static UrlMapping create(
            String shortCode,
            String originalUrl,
            Instant expiryAt) {

        return new UrlMapping(shortCode, originalUrl, expiryAt);
    }

    public Long getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public String getShortCode() {
        return shortCode;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiryAt() {
        return expiryAt;
    }

    public Instant getLastAccessedAt() {
        return lastAccessedAt;
    }

    public long getClickCount() {
        return clickCount;
    }

    public boolean isActive() {
        return active;
    }

    /**
     * Returns true if the URL can still be accessed.
     */
    public boolean isAccessible(Instant now) {

        Objects.requireNonNull(now, "now");

        return active &&
                (expiryAt == null || !now.isAfter(expiryAt));
    }

    /**
     * Records a successful redirect.
     */
    public void recordHit(Instant accessedAt) {

        Objects.requireNonNull(accessedAt, "accessedAt");

        if (!active) {
            throw new IllegalStateException(
                    "Cannot record hit for an inactive URL.");
        }

        clickCount++;
        lastAccessedAt = accessedAt;
    }

    /**
     * Performs a logical delete.
     */
    public void deactivate() {
        this.active = false;
    }

    private static String validateShortCode(String shortCode) {

        String value = Objects.requireNonNull(shortCode, "shortCode").strip();

        if (value.isBlank()) {
            throw new IllegalArgumentException("shortCode cannot be blank");
        }

        return value;
    }

    private static String validateOriginalUrl(String originalUrl) {

        String value = Objects.requireNonNull(originalUrl, "originalUrl").strip();

        if (value.isBlank()) {
            throw new IllegalArgumentException("originalUrl cannot be blank");
        }

        return value;
    }

    @Override
    public final boolean equals(Object other) {

        if (this == other) {
            return true;
        }

        if (other == null || Hibernate.getClass(this) != Hibernate.getClass(other)) {
            return false;
        }

        UrlMapping that = (UrlMapping) other;

        return id != null && id.equals(that.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(Hibernate.getClass(this), id);
    }
}
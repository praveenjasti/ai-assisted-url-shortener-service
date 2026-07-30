package com.schwab.assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security credentials for administrative access.
 */
@ConfigurationProperties(prefix = "app.security")
public record AppSecurityProperties(
        String adminUsername,
        String adminPassword
) {
}

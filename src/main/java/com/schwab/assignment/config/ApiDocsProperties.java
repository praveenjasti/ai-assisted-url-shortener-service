package com.schwab.assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.api-docs")
public record ApiDocsProperties(
        String title,
        String version,
        String description,
        String contactName,
        String contactEmail
) {
}
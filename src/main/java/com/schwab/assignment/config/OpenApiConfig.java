package com.schwab.assignment.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata configuration for the published REST contract.
 */
@Configuration
public class OpenApiConfig {

    private final ApiDocsProperties properties;

    public OpenApiConfig(ApiDocsProperties properties) {
        this.properties = properties;
    }

    @Bean
    public OpenAPI urlShortenerOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title(properties.title())
                        .version(properties.version())
                        .description(properties.description())
                        .contact(new Contact()
                                .name(properties.contactName())
                                .email(properties.contactEmail())));
    }
}
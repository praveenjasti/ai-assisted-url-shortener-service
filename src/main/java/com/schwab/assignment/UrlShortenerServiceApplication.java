package com.schwab.assignment;

import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Spring Boot entry point for the URL shortener service.
 */
@SpringBootApplication
@EnableCaching
@ConfigurationPropertiesScan
public class UrlShortenerServiceApplication {

    private UrlShortenerServiceApplication() {
        // Prevent instantiation
    }

    public static void main(String[] args) {
        SpringApplication.run(UrlShortenerServiceApplication.class, args);
        System.out.println("user.timezone = " + System.getProperty("user.timezone"));
        System.out.println("ZoneId = " + java.time.ZoneId.systemDefault());
    }
}

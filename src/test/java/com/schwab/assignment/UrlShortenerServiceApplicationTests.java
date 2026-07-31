package com.schwab.assignment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Smoke test that verifies the Spring application context starts successfully.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "app.cache.clear-on-startup=false")
@ActiveProfiles("test")
@Tag("integration")
class UrlShortenerServiceApplicationTests extends PostgresContainerSupport {

    @Test
    void contextLoads() {
    }
}

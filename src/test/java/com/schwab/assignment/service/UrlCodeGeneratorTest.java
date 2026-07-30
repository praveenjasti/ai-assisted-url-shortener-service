package com.schwab.assignment.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlCodeGeneratorTest {

    private static final String ALPHANUMERIC_REGEX = "^[0-9a-zA-Z]{8}$";

    @Test
    void generate_shouldReturnEightCharacterAlphaNumericCode() {
        // Arrange
        UrlCodeGenerator generator = new UrlCodeGenerator();

        // Act
        String code = generator.generate();

        // Assert
        assertEquals(8, code.length());
        assertTrue(code.matches(ALPHANUMERIC_REGEX));
    }

    @Test
    void generate_shouldOnlyUseSupportedAlphabetAcrossManySamples() {
        // Arrange
        UrlCodeGenerator generator = new UrlCodeGenerator();

        // Act + Assert
        for (int i = 0; i < 500; i++) {
            String code = generator.generate();
            assertTrue(code.matches(ALPHANUMERIC_REGEX), "Generated code contained unsupported characters: " + code);
        }
    }
}

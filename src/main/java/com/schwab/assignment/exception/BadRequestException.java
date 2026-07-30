package com.schwab.assignment.exception;

/**
 * Domain exception for invalid requests or business rule violations.
 */
public final class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}

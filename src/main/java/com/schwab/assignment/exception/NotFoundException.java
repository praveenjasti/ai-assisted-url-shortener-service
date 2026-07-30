package com.schwab.assignment.exception;

/**
 * Domain exception when a requested resource is not found.
 */
public final class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}

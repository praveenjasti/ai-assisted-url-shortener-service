package com.schwab.assignment.exception;

/**
 * Domain exception for conflicting request intent.
 */
public final class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}

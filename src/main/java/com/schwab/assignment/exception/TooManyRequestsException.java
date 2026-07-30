package com.schwab.assignment.exception;

/**
 * Domain exception raised when request rate limits are exceeded.
 */
public final class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}

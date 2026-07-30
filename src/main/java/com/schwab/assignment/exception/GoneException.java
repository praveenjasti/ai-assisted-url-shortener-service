package com.schwab.assignment.exception;

/**
 * Domain exception for resources that once existed but are no longer usable.
 */
public final class GoneException extends RuntimeException {

    public GoneException(String message) {
        super(message);
    }
}

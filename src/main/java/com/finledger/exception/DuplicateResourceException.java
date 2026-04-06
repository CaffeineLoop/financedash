package com.finledger.exception;

/**
 * Thrown when a creation request would violate a uniqueness constraint
 * (e.g. duplicate email, duplicate idempotency key used with different payload).
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}

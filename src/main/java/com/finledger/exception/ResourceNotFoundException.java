package com.finledger.exception;

import java.util.UUID;

/**
 * Thrown when a requested resource cannot be located in the data store.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException forUser(String email) {
        return new ResourceNotFoundException("User not found with email: " + email);
    }

    public static ResourceNotFoundException forUser(UUID id) {
        return new ResourceNotFoundException("User not found with id: " + id);
    }

    public static ResourceNotFoundException forFinancialRecord(UUID id) {
        return new ResourceNotFoundException("FinancialRecord not found with id: " + id);
    }
}

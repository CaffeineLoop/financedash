package com.finledger.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Value;

/**
 * Inbound credentials for the login endpoint.
 */
@Value
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message   = "Email must be a valid email address")
    String email;

    @NotBlank(message = "Password is required")
    String password;
}

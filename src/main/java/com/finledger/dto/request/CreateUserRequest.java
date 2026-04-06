package com.finledger.dto.request;

import com.finledger.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Value;

/**
 * Inbound payload for creating a new user account.
 *
 * <p>The {@code password} field carries the user's raw password —
 * the service layer hashes it before persistence.
 */
@Value
public class CreateUserRequest {

    @NotBlank(message = "Email is required")
    @Email(message   = "Email must be a valid email address")
    String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    String password;

    @NotNull(message = "Role is required")
    Role role;
}

package com.finledger.dto.response;

import com.finledger.entity.User;
import com.finledger.entity.enums.Role;
import com.finledger.entity.enums.UserStatus;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbound representation of a {@link User}.
 *
 * <p>The password hash is deliberately excluded — never serialized to the API.
 */
@Value
@Builder
public class UserResponse {

    UUID        id;
    String      email;
    Role        role;
    UserStatus  status;
    Instant     createdAt;
    Instant     updatedAt;

    /** Maps a {@link User} entity to this response DTO. */
    public static UserResponse from(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .role(user.getRole())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}

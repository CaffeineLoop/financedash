package com.finledger.security;

import lombok.Builder;
import lombok.Value;

/**
 * Immutable response returned to the caller after a successful login.
 *
 * <p>Designed to be serialized directly into the HTTP response body at the
 * controller layer — keep this flat and DTO-like; no entity references.
 */
@Value
@Builder
public class AuthResponse {

    /** The signed JWT the client must include in subsequent requests. */
    String accessToken;

    /** Always {@code "Bearer"} — indicates the token type per RFC 6750. */
    @Builder.Default
    String tokenType = "Bearer";

    /** UTC epoch milliseconds at which the token expires. */
    long expiresAt;

    /** The authenticated user's email address. */
    String email;

    /** The authenticated user's role. */
    String role;
}

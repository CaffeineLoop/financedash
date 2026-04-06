package com.finledger.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Type-safe binding for {@code jwt.*} properties in {@code application.yml}.
 *
 * <pre>
 * jwt:
 *   secret:         &lt;base64-encoded 256-bit key&gt;
 *   expiration-ms:  86400000   # 24 h
 * </pre>
 *
 * Bean validation runs at startup — a missing or blank secret fails fast
 * rather than surfacing as a cryptic NPE at the first login attempt.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /** Base64-encoded HMAC-SHA256 signing secret. Must be at least 32 bytes decoded. */
    @NotBlank(message = "jwt.secret must not be blank")
    private String secret;

    /** Token validity in milliseconds. Defaults to 86 400 000 (24 hours). */
    @Min(value = 1000, message = "jwt.expiration-ms must be at least 1000 ms")
    private long expirationMs = 86_400_000L;
}

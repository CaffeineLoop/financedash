package com.finledger.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

/**
 * Stateless utility for JWT operations: generation, parsing, and validation.
 *
 * <h3>Token structure</h3>
 * <pre>
 * Header : { alg: HS256 }
 * Payload: {
 *   sub  : &lt;email&gt;,
 *   role : &lt;ADMIN | ANALYST | VIEWER&gt;,
 *   iat  : &lt;issued-at epoch seconds&gt;,
 *   exp  : &lt;expiry epoch seconds&gt;
 * }
 * </pre>
 *
 * <h3>Key derivation</h3>
 * <p>The secret from {@link JwtProperties} is Base64-decoded and used as the raw
 * key material for HMAC-SHA256. The key must be at least 256 bits (32 bytes) to
 * satisfy the JJWT minimum for HS256.
 */
@Slf4j
@Component
public class JwtUtil {

    /** Custom claim name carrying the user's role. */
    public static final String CLAIM_ROLE = "role";

    private final SecretKey  signingKey;
    private final long       expirationMs;

    public JwtUtil(JwtProperties jwtProperties) {
        byte[] keyBytes = Base64.getDecoder().decode(
                jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.signingKey   = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = jwtProperties.getExpirationMs();
    }

    // ── Generate ──────────────────────────────────────────────────────────────

    /**
     * Builds and signs a JWT for the given subject (email) and role.
     *
     * @param email the user's email address — used as the JWT subject
     * @param role  the user's RBAC role — embedded as a custom claim
     * @return a compact, URL-safe JWT string
     */
    public String generateToken(String email, String role) {
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .subject(email)
                .claim(CLAIM_ROLE, role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs))
                .signWith(signingKey)
                .compact();
    }

    // ── Extract ───────────────────────────────────────────────────────────────

    /**
     * Extracts the email (JWT subject) from a token.
     *
     * @param token a compact JWT string (without the {@code Bearer } prefix)
     * @return the email embedded in the {@code sub} claim
     * @throws JwtException if the token is malformed, expired, or has an invalid signature
     */
    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    /**
     * Extracts the role claim from a token.
     *
     * @param token a compact JWT string
     * @return the role string (e.g. {@code "ADMIN"})
     * @throws JwtException if the token is invalid
     */
    public String extractRole(String token) {
        return parseClaims(token).get(CLAIM_ROLE, String.class);
    }

    // ── Validate ──────────────────────────────────────────────────────────────

    /**
     * Returns {@code true} if the token has a valid signature, is not expired,
     * and its subject matches the supplied email.
     *
     * <p>Parsing exceptions are caught and logged at DEBUG level so that invalid
     * tokens result in a clean {@code false} rather than a 500 error.
     *
     * @param token the compact JWT string to validate
     * @param email the email to verify against the token's subject
     * @return {@code true} if valid; {@code false} otherwise
     */
    public boolean isTokenValid(String token, String email) {
        try {
            String subject = extractEmail(token);
            return subject.equals(email) && !isTokenExpired(token);
        } catch (ExpiredJwtException e) {
            log.debug("JWT expired for email={}", email);
            return false;
        } catch (JwtException e) {
            log.debug("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private boolean isTokenExpired(String token) {
        return parseClaims(token).getExpiration().before(new Date());
    }

    /**
     * Parses and verifies the token signature, returning the full {@link Claims} body.
     *
     * @throws JwtException (unchecked) on any parse or signature failure
     */
    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}

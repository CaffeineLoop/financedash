package com.finledger.security;

import com.finledger.entity.User;
import com.finledger.entity.enums.Role;
import com.finledger.entity.enums.UserStatus;
import com.finledger.exception.DuplicateResourceException;
import com.finledger.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

/**
 * Handles credential verification and JWT issuance for the authentication flow.
 *
 * <h3>Login flow</h3>
 * <ol>
 *   <li>Delegate email + password validation to Spring Security's
 *       {@link AuthenticationManager} (which uses {@link CustomUserDetailsService}
 *       and BCrypt comparison internally).</li>
 *   <li>Re-check that the account is {@code ACTIVE} — a guard against a race
 *       condition where the account is deactivated between the
 *       {@code UserDetailsService} load and the token issuance.</li>
 *   <li>Generate and return a signed JWT via {@link JwtUtil}.</li>
 * </ol>
 *
 * <h3>Register flow</h3>
 * <ol>
 *   <li>Reject duplicate email addresses immediately.</li>
 *   <li>Hash the raw password with BCrypt.</li>
 *   <li>Persist the new {@link User} account via {@link UserRepository}.</li>
 *   <li>Issue and return a signed JWT — no separate login step required.</li>
 * </ol>
 *
 * <p>All Spring Security {@link AuthenticationException} subtypes (bad credentials,
 * disabled account, locked account) propagate to the caller — the controller maps
 * them to appropriate HTTP status codes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository        userRepository;
    private final JwtUtil               jwtUtil;
    private final JwtProperties         jwtProperties;
    private final PasswordEncoder       passwordEncoder;

    // ── Login ─────────────────────────────────────────────────────────────────

    /**
     * Validates the supplied credentials and, on success, issues a JWT.
     *
     * @param email    the user's email address
     * @param password the user's raw (unhashed) password
     * @return an {@link AuthResponse} carrying the signed token and metadata
     * @throws BadCredentialsException if the email or password is incorrect
     * @throws DisabledException       if the account is {@code INACTIVE}
     */
    @Transactional(readOnly = true)
    public AuthResponse login(String email, String password) {
        Assert.hasText(email,    "email must not be blank");
        Assert.hasText(password, "password must not be blank");

        // ── 1. Authenticate via Spring Security ────────────────────────────
        // Throws BadCredentialsException / DisabledException on failure
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password));

        log.info("Successful authentication for email={}", email);

        // ── 2. Load the domain User to access role and status ──────────────
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException(
                        "User not found after authentication — this should not happen"));

        // ── 3. Guard against post-authentication status change ─────────────
        if (user.getStatus() == UserStatus.INACTIVE) {
            log.warn("Login blocked post-auth for inactive account: email={}", email);
            throw new DisabledException("Account is inactive");
        }

        // ── 4. Issue token ─────────────────────────────────────────────────
        String token    = jwtUtil.generateToken(user.getEmail(), user.getRole().name());
        long   expiresAt = System.currentTimeMillis() + jwtProperties.getExpirationMs();

        log.debug("Issued JWT for email={}, role={}, expiresAt={}",
                user.getEmail(), user.getRole(), expiresAt);

        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresAt(expiresAt)
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
    }

    // ── Register ──────────────────────────────────────────────────────────────

    /**
     * Creates a new user account and immediately issues a signed JWT.
     *
     * <p>Password hashing is performed here — the caller supplies the raw
     * plaintext password and this method stores the BCrypt hash in
     * {@code passwordHash} on the {@link User} entity.
     *
     * @param email    the desired email address (must be unique)
     * @param password the raw plaintext password (minimum 8 characters enforced at the DTO layer)
     * @param role     the RBAC role to assign to the new account
     * @return an {@link AuthResponse} carrying the signed token and metadata
     * @throws DuplicateResourceException if the email address is already registered
     */
    @Transactional
    public AuthResponse register(String email, String password, Role role) {
        Assert.hasText(email,    "email must not be blank");
        Assert.hasText(password, "password must not be blank");
        Assert.notNull(role,     "role must not be null");

        // ── 1. Reject duplicate email ──────────────────────────────────────
        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateResourceException(
                    "A user with email '" + email + "' already exists");
        }

        // ── 2. Hash password and persist new user ──────────────────────────
        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(role)
                .status(UserStatus.ACTIVE)
                .build();

        User saved = userRepository.save(user);
        log.info("Registered new user email={}, role={}", saved.getEmail(), saved.getRole());

        // ── 3. Issue token — no separate login step required ───────────────
        String token    = jwtUtil.generateToken(saved.getEmail(), saved.getRole().name());
        long   expiresAt = System.currentTimeMillis() + jwtProperties.getExpirationMs();

        log.debug("Issued JWT for email={}, role={}, expiresAt={}",
                saved.getEmail(), saved.getRole(), expiresAt);

        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresAt(expiresAt)
                .email(saved.getEmail())
                .role(saved.getRole().name())
                .build();
    }
}

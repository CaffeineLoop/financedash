package com.finledger.controller;

import com.finledger.dto.request.LoginRequest;
import com.finledger.dto.request.RegisterRequest;
import com.finledger.security.AuthResponse;
import com.finledger.security.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication endpoints — no JWT required.
 *
 * <p>These paths are whitelisted in {@code SecurityConfig} under
 * {@code /api/auth/**} so they are reachable without a Bearer token.
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Authenticates the caller and issues a signed JWT.
     *
     * <p>On success returns {@code 200 OK} with the token in the body.
     * On bad credentials returns {@code 401 Unauthorized} (handled by
     * {@code GlobalExceptionHandler}).
     *
     * <pre>
     * POST /api/auth/login
     * {
     *   "email":    "alice@example.com",
     *   "password": "secret123"
     * }
     * </pre>
     *
     * @param request validated login credentials
     * @return {@link AuthResponse} containing the JWT and token metadata
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        log.info("Login attempt for email={}", request.getEmail());

        AuthResponse response = authService.login(request.getEmail(), request.getPassword());

        return ResponseEntity.ok(response);
    }

    /**
     * Registers a new user account and immediately issues a signed JWT.
     *
     * <p>On success returns {@code 201 Created} with the token in the body.
     * On duplicate email returns {@code 409 Conflict} (handled by
     * {@code GlobalExceptionHandler}).
     *
     * <pre>
     * POST /api/auth/register
     * {
     *   "email":    "bob@example.com",
     *   "password": "secret123",
     *   "role":     "ANALYST"
     * }
     * </pre>
     *
     * @param request validated registration payload
     * @return {@link AuthResponse} containing the JWT and token metadata
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        log.info("Registration attempt for email={}, role={}", request.getEmail(), request.getRole());

        AuthResponse response = authService.register(
                request.getEmail(),
                request.getPassword(),
                request.getRole()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}

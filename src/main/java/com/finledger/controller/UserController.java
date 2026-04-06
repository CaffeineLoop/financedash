package com.finledger.controller;

import com.finledger.dto.request.CreateUserRequest;
import com.finledger.dto.response.UserResponse;
import com.finledger.entity.User;
import com.finledger.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for user account management.
 *
 * <p>All endpoints in this controller are restricted to {@code ADMIN} via
 * class-level {@code @PreAuthorize}. Individual methods may refine this
 * further if needed in future.
 *
 * <h3>RBAC summary</h3>
 * <ul>
 *   <li>{@code ADMIN} — full access to all operations</li>
 *   <li>{@code ANALYST} — no access (403)</li>
 *   <li>{@code VIEWER} — no access (403)</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService     userService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates a new user account.
     *
     * <pre>
     * POST /api/users
     * {
     *   "email":    "bob@example.com",
     *   "password": "secret123",
     *   "role":     "ANALYST"
     * }
     * </pre>
     *
     * @return {@code 201 Created} with a {@code Location} header and the new user
     */
    @PostMapping
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request
    ) {
        log.info("Admin creating user email={}, role={}", request.getEmail(), request.getRole());

        String hashedPassword = passwordEncoder.encode(request.getPassword());
        User created = userService.createUser(
                request.getEmail(), hashedPassword, request.getRole());

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();

        return ResponseEntity.created(location).body(UserResponse.from(created));
    }

    /**
     * Lists all users in the system.
     *
     * <pre>GET /api/users</pre>
     *
     * @return {@code 200 OK} with a list of all users (passwords excluded)
     */
    @GetMapping
    public ResponseEntity<List<UserResponse>> listUsers() {
        List<UserResponse> users = userService.findAll()
                .stream()
                .map(UserResponse::from)
                .toList();

        return ResponseEntity.ok(users);
    }

    /**
     * Activates a previously inactive user account.
     *
     * <pre>PATCH /api/users/{id}/activate</pre>
     *
     * @param id      the UUID of the user to activate
     * @param actor   the currently authenticated admin (injected by Spring Security)
     * @param request the HTTP request (used to extract the caller's IP address)
     * @return {@code 200 OK} with the updated user
     */
    @PatchMapping("/{id}/activate")
    public ResponseEntity<UserResponse> activateUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails actor,
            HttpServletRequest request
    ) {
        log.info("Admin activating user id={}", id);

        User actorEntity = userService.getUserByEmail(actor.getUsername());
        User updated     = userService.activateUser(id, actorEntity, getClientIp(request));

        return ResponseEntity.ok(UserResponse.from(updated));
    }

    /**
     * Deactivates an active user account, preventing future logins.
     *
     * <pre>PATCH /api/users/{id}/deactivate</pre>
     *
     * @param id      the UUID of the user to deactivate
     * @param actor   the currently authenticated admin
     * @param request the HTTP request (used to extract the caller's IP address)
     * @return {@code 200 OK} with the updated user
     */
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<UserResponse> deactivateUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails actor,
            HttpServletRequest request
    ) {
        log.info("Admin deactivating user id={}", id);

        User actorEntity = userService.getUserByEmail(actor.getUsername());
        User updated     = userService.deactivateUser(id, actorEntity, getClientIp(request));

        return ResponseEntity.ok(UserResponse.from(updated));
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Extracts the real client IP, honouring the {@code X-Forwarded-For} header
     * set by reverse proxies (nginx, load balancers, etc.).
     */
    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

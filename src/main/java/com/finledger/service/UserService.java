package com.finledger.service;

import com.finledger.entity.User;
import com.finledger.entity.enums.AuditAction;
import com.finledger.entity.enums.Role;
import com.finledger.entity.enums.UserStatus;
import com.finledger.exception.DuplicateResourceException;
import com.finledger.exception.ResourceNotFoundException;
import com.finledger.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.UUID;

/**
 * Business operations for {@link User} lifecycle management.
 *
 * <p>All state-changing methods write an audit entry inside the same transaction
 * so that a rollback on the primary operation also rolls back the audit row —
 * the two are always consistent.
 *
 * <p>Password hashing is the caller's responsibility before invoking
 * {@link #createUser}; this service stores whatever string it receives
 * in the {@code password} field verbatim.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository  userRepository;
    private final AuditService    auditService;

    // ── Create ────────────────────────────────────────────────────────────────

    /**
     * Persists a new user account.
     *
     * <p>Rejects the request if a user with the same email already exists.
     * The caller must supply a pre-hashed password — plaintext passwords are
     * never accepted at this layer.
     *
     * @param email          unique email address
     * @param hashedPassword bcrypt / argon2 hash of the user's password
     * @param role           RBAC role to assign
     * @return the saved {@link User} entity (with generated id and timestamps)
     * @throws DuplicateResourceException if the email is already registered
     */
    @Transactional
    public User createUser(String email, String hashedPassword, Role role) {
        Assert.hasText(email,          "email must not be blank");
        Assert.hasText(hashedPassword, "hashedPassword must not be blank");
        Assert.notNull(role,           "role must not be null");

        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateResourceException(
                "A user with email '" + email + "' already exists");
        }

        User user = User.builder()
                .email(email)
                .passwordHash(hashedPassword)
                .role(role)
                .status(UserStatus.ACTIVE)
                .build();

        User saved = userRepository.save(user);
        log.info("Created user [id={}, email={}, role={}]", saved.getId(), saved.getEmail(), saved.getRole());

        auditService.log(
                saved,                          // actor = the new user themselves
                AuditAction.CREATE,
                User.class.getSimpleName(),
                saved.getId(),
                auditPayload(saved),
                null                            // no IP at creation time (system call)
        );

        return saved;
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    /**
     * Fetches a user by their email address.
     *
     * @param email the email to search for (case-sensitive)
     * @return the matching {@link User}
     * @throws ResourceNotFoundException if no user with that email exists
     */
    @Transactional(readOnly = true)
    public User getUserByEmail(String email) {
        Assert.hasText(email, "email must not be blank");

        return userRepository.findByEmail(email)
                .orElseThrow(() -> ResourceNotFoundException.forUser(email));
    }

    /**
     * Fetches a user by their primary key.
     *
     * @param id the UUID of the user
     * @return the matching {@link User}
     * @throws ResourceNotFoundException if no user with that id exists
     */
    @Transactional(readOnly = true)
    public User getUserById(UUID id) {
        Assert.notNull(id, "id must not be null");

        return userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.forUser(id));
    }

    @Transactional(readOnly = true)
    public java.util.List<User> findAll() {
        return userRepository.findAll();
    }

    // ── Status management ─────────────────────────────────────────────────────

    /**
     * Sets a user's status to {@link UserStatus#ACTIVE}.
     *
     * <p>Idempotent — activating an already-active user is a no-op (no audit entry
     * is written for a no-op transition).
     *
     * @param userId the UUID of the user to activate
     * @param actor  the user performing the action (for audit)
     * @param ipAddress the originating IP address (may be {@code null})
     * @return the updated {@link User}
     */
    @Transactional
    public User activateUser(UUID userId, User actor, String ipAddress) {
        User user = getUserById(userId);

        if (user.getStatus() == UserStatus.ACTIVE) {
            log.debug("User [id={}] is already ACTIVE — skipping", userId);
            return user;
        }

        user.setStatus(UserStatus.ACTIVE);
        User saved = userRepository.save(user);
        log.info("Activated user [id={}] by actor [id={}]", userId, actor.getId());

        auditService.log(actor, AuditAction.UPDATE,
                User.class.getSimpleName(), saved.getId(),
                "{\"status\":\"ACTIVE\"}", ipAddress);

        return saved;
    }

    /**
     * Sets a user's status to {@link UserStatus#INACTIVE}, preventing login.
     *
     * <p>Idempotent — deactivating an already-inactive user is a no-op.
     *
     * @param userId    the UUID of the user to deactivate
     * @param actor     the user performing the action (for audit)
     * @param ipAddress the originating IP address (may be {@code null})
     * @return the updated {@link User}
     */
    @Transactional
    public User deactivateUser(UUID userId, User actor, String ipAddress) {
        User user = getUserById(userId);

        if (user.getStatus() == UserStatus.INACTIVE) {
            log.debug("User [id={}] is already INACTIVE — skipping", userId);
            return user;
        }

        user.setStatus(UserStatus.INACTIVE);
        User saved = userRepository.save(user);
        log.info("Deactivated user [id={}] by actor [id={}]", userId, actor.getId());

        auditService.log(actor, AuditAction.UPDATE,
                User.class.getSimpleName(), saved.getId(),
                "{\"status\":\"INACTIVE\"}", ipAddress);

        return saved;
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** Minimal JSON snapshot of a User for the audit payload (no password). */
    private String auditPayload(User u) {
        return String.format(
                "{\"id\":\"%s\",\"email\":\"%s\",\"role\":\"%s\",\"status\":\"%s\"}",
                u.getId(), u.getEmail(), u.getRole(), u.getStatus());
    }
}

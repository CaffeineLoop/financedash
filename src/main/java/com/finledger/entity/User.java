package com.finledger.entity;

import com.finledger.entity.enums.Role;
import com.finledger.entity.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * Represents an authenticated principal in the FinLedger system.
 *
 * <p>Passwords are stored pre-hashed; this entity never holds plaintext credentials.
 * Role and status columns are persisted as readable strings (EnumType.STRING)
 * to keep migration scripts and audit logs human-readable.
 */
@Entity
@Table(
    name = "users",
    indexes = {
        @Index(name = "idx_users_email", columnList = "email", unique = true)
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "password")   // never leak hashed password in logs
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class User {

    // ── Identity ──────────────────────────────────────────────────────────

    @Id
    @GeneratedValue
    @UuidGenerator
    @EqualsAndHashCode.Include
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ── Credentials ───────────────────────────────────────────────────────

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    /**
     * BCrypt or Argon2 hash of the user's password.
     * Never populated from or exposed to the API layer.
     */
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    // ── Access control ────────────────────────────────────────────────────

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;

    // ── Audit timestamps ──────────────────────────────────────────────────

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

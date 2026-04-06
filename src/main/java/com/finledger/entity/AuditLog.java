package com.finledger.entity;

import com.finledger.entity.enums.AuditAction;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable append-only record of a state-changing operation in the system.
 *
 * <h3>Design notes</h3>
 * <ul>
 *   <li><b>Immutability</b> – no {@code @UpdateTimestamp}, no {@code @Setter} on
 *       write-sensitive fields, and all columns are {@code updatable = false}.
 *       Once persisted an audit entry must never be modified.</li>
 *   <li><b>Long PK</b> – sequential {@code BIGSERIAL} gives natural chronological
 *       ordering and efficient append performance compared to random UUIDs.</li>
 *   <li><b>actor nullable</b> – allows recording system/automated actions where no
 *       human user is the initiator (e.g. scheduled jobs, migration scripts).</li>
 *   <li><b>payload as TEXT</b> – stores a JSON snapshot of the entity before/after
 *       the mutation. Using TEXT (vs {@code jsonb}) keeps the entity layer free of
 *       PostgreSQL-specific types; cast to {@code jsonb} in queries if needed.</li>
 * </ul>
 */
@Entity
@Table(
    name = "audit_log",
    indexes = {
        @Index(name = "idx_al_actor",        columnList = "actor_id"),
        @Index(name = "idx_al_entity",       columnList = "entity_type, entity_id"),
        @Index(name = "idx_al_timestamp",    columnList = "timestamp"),
        @Index(name = "idx_al_action",       columnList = "action")
    }
)
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class AuditLog {

    // ── Identity ──────────────────────────────────────────────────────────

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    // ── Who performed the action ──────────────────────────────────────────

    /**
     * The authenticated user who triggered this change.
     * Nullable to accommodate system-initiated operations.
     * Lazy-loaded; most audit queries only need the actor ID.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id", updatable = false)
    private User actor;

    // ── What happened ─────────────────────────────────────────────────────

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20, updatable = false)
    private AuditAction action;

    /**
     * Simple class name of the mutated domain object, e.g. {@code "FinancialRecord"}.
     */
    @Column(name = "entity_type", nullable = false, length = 100, updatable = false)
    private String entityType;

    /**
     * Primary key of the mutated entity, stored as UUID regardless of the
     * entity's own PK type to keep the schema uniform.
     */
    @Column(name = "entity_id", nullable = false, updatable = false)
    private UUID entityId;

    /**
     * JSON snapshot of the relevant state (e.g. before/after diff, or full DTO).
     * Stored as TEXT; structure is determined by the service writing the log.
     */
    @Column(name = "payload", columnDefinition = "jsonb", updatable = false)
    private String payload;

    // ── When & where ──────────────────────────────────────────────────────

    /**
     * UTC instant the mutation was committed.
     * Populated at construction time in the service layer; not auto-generated
     * here so that batch imports can backfill accurate timestamps.
     */
    @Column(name = "timestamp", nullable = false, updatable = false)
    private Instant timestamp;

    /**
     * IPv4 or IPv6 address of the originating HTTP request.
     * May be null for internal/system-originated events.
     */
    @Column(name = "ip_address", length = 45, updatable = false)   // 45 = max IPv6 length
    private String ipAddress;
}

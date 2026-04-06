package com.finledger.repository;

import com.finledger.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Persistence operations for {@link AuditLog} entries.
 *
 * <p>The audit log is append-only. This repository exposes only read methods
 * beyond the base {@link JpaRepository} — existing audit entries must never
 * be mutated at the application layer.
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    // ── Paginated (for API endpoints) ─────────────────────────────────────────

    /**
     * Returns a paginated view of all audit entries, newest first,
     * with the actor eagerly fetched to avoid LazyInitializationException
     * during DTO mapping.
     */
    @Query("""
            SELECT a FROM AuditLog a
            LEFT JOIN FETCH a.actor
            ORDER BY a.timestamp DESC
            """)
    Page<AuditLog> findAllWithActor(Pageable pageable);

    // ── Actor-scoped queries ──────────────────────────────────────────────────

    @Query("""
            SELECT a FROM AuditLog a
            WHERE  a.actor.id = :actorId
            ORDER BY a.timestamp DESC
            """)
    List<AuditLog> findByActorId(@Param("actorId") UUID actorId);

    // ── Entity-scoped queries ─────────────────────────────────────────────────

    @Query("""
            SELECT a FROM AuditLog a
            WHERE  a.entityType = :entityType
            AND    a.entityId   = :entityId
            ORDER BY a.timestamp ASC
            """)
    List<AuditLog> findByEntityTypeAndEntityId(
            @Param("entityType") String entityType,
            @Param("entityId")   UUID   entityId
    );

    // ── Time-range queries ────────────────────────────────────────────────────

    @Query("""
            SELECT a FROM AuditLog a
            WHERE  a.timestamp >= :from
            AND    a.timestamp <= :to
            ORDER BY a.timestamp ASC
            """)
    List<AuditLog> findByTimestampBetween(
            @Param("from") Instant from,
            @Param("to")   Instant to
    );
}

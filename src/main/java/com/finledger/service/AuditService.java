package com.finledger.service;

import com.finledger.entity.AuditLog;
import com.finledger.entity.User;
import com.finledger.entity.enums.AuditAction;
import com.finledger.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Central service for writing and reading immutable audit log entries.
 *
 * <h3>Transaction semantics</h3>
 * <p>{@link #log} uses {@link Propagation#MANDATORY} — it must be called from
 * within an existing transaction so the audit row and the business operation
 * commit or roll back atomically.
 *
 * <p>{@link #logIndependent} uses {@link Propagation#REQUIRES_NEW} for cases
 * where the audit entry must survive a rollback (e.g. recording a failed attempt).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    // ── Write ─────────────────────────────────────────────────────────────────

    @Transactional(propagation = Propagation.MANDATORY)
    public AuditLog log(
            User        actor,
            AuditAction action,
            String      entityType,
            UUID        entityId,
            String      payload,
            String      ipAddress
    ) {
        AuditLog entry = AuditLog.builder()
                .actor(actor)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .payload(payload)
                .timestamp(Instant.now())
                .ipAddress(ipAddress)
                .build();

        AuditLog saved = auditLogRepository.save(entry);

        log.debug("Audit [action={}, entity={}, id={}, actor={}]",
                action, entityType, entityId,
                actor != null ? actor.getId() : "SYSTEM");

        return saved;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog logIndependent(
            User        actor,
            AuditAction action,
            String      entityType,
            UUID        entityId,
            String      payload,
            String      ipAddress
    ) {
        return log(actor, action, entityType, entityId, payload, ipAddress);
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    /**
     * Returns a paginated list of all audit entries, newest first.
     * Actor is JOIN FETCHed to avoid LazyInitializationException during DTO mapping.
     */
    @Transactional(readOnly = true)
    public Page<AuditLog> getAuditLogs(Pageable pageable) {
        return auditLogRepository.findAllWithActor(pageable);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getAuditLogByActor(UUID actorId) {
        return auditLogRepository.findByActorId(actorId);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getAuditLogForEntity(String entityType, UUID entityId) {
        return auditLogRepository.findByEntityTypeAndEntityId(entityType, entityId);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getAuditLogBetween(Instant from, Instant to) {
        return auditLogRepository.findByTimestampBetween(from, to);
    }
}

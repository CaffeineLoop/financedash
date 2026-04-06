package com.finledger.service;

import com.finledger.dto.response.FinancialRecordResponse;
import com.finledger.entity.FinancialRecord;
import com.finledger.entity.User;
import com.finledger.entity.enums.AuditAction;
import com.finledger.entity.enums.RecordType;
import com.finledger.exception.ResourceNotFoundException;
import com.finledger.repository.FinancialRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Business operations for {@link FinancialRecord} lifecycle management.
 *
 * <h3>Idempotency contract</h3>
 * <p>{@link #createRecord} checks the idempotency key and creates or returns
 * in a single transaction, returning a {@link RecordCreateResult} that tells
 * the controller whether this was a new creation or a replay — with no second
 * database round-trip required.
 *
 * <h3>Optimistic locking</h3>
 * <p>{@link #updateRecord} relies on the {@code @Version} field on the entity.
 * If two concurrent requests attempt to update the same record, the second one
 * receives an {@link ObjectOptimisticLockingFailureException}.
 *
 * <h3>Soft delete</h3>
 * <p>Records are never physically removed. {@link #softDeleteRecord} sets
 * {@code deletedAt} to the current instant. The {@code @SQLRestriction} on the
 * entity ensures all subsequent queries automatically exclude them.
 *
 * <h3>Audit</h3>
 * <p>Every state change writes an audit entry inside the same transaction via
 * {@link AuditService#log} ({@code Propagation.MANDATORY}).
 *
 * <h3>DTO boundary</h3>
 * <p>All public read-returning methods map entities to DTOs inside the transaction.
 * {@code createdBy} is fetched eagerly on the entity, so it is always available
 * regardless of session state — no proxy initialization issues possible.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinancialRecordService {

    private final FinancialRecordRepository financialRecordRepository;
    private final AuditService              auditService;

    // ── Create ────────────────────────────────────────────────────────────────

    /**
     * Creates a new financial record, or returns the existing one if the supplied
     * idempotency key has already been used — all within a single transaction.
     *
     * @param amount         positive monetary amount
     * @param type           INCOME or EXPENSE
     * @param category       business category label
     * @param date           date the event occurred (no time component)
     * @param description    optional free-text description
     * @param idempotencyKey client-generated unique key for deduplication
     * @param createdBy      the user creating this record
     * @param ipAddress      originating request IP (may be {@code null})
     * @return {@link RecordCreateResult} containing the mapped DTO and a creation flag
     */
    @Transactional
    public RecordCreateResult createRecord(
            BigDecimal amount,
            RecordType type,
            String     category,
            LocalDate  date,
            String     description,
            String     idempotencyKey,
            User       createdBy,
            String     ipAddress
    ) {
        Assert.notNull(amount,         "amount must not be null");
        Assert.isTrue(amount.compareTo(BigDecimal.ZERO) > 0, "amount must be positive");
        Assert.notNull(type,           "type must not be null");
        Assert.hasText(category,       "category must not be blank");
        Assert.notNull(date,           "date must not be null");
        Assert.hasText(idempotencyKey, "idempotencyKey must not be blank");
        Assert.notNull(createdBy,      "createdBy must not be null");

        Optional<FinancialRecord> existing =
                financialRecordRepository.findByIdempotencyKey(idempotencyKey);

        if (existing.isPresent()) {
            log.info("Idempotent return for key='{}' → record [id={}]",
                    idempotencyKey, existing.get().getId());
            return new RecordCreateResult(FinancialRecordResponse.from(existing.get()), true);
        }

        FinancialRecord record = FinancialRecord.builder()
                .amount(amount)
                .type(type)
                .category(category)
                .date(date)
                .description(description)
                .idempotencyKey(idempotencyKey)
                .createdBy(createdBy)
                .build();

        FinancialRecord saved = financialRecordRepository.save(record);
        log.info("Created FinancialRecord [id={}, type={}, amount={}, key={}]",
                saved.getId(), type, amount, idempotencyKey);

        auditService.log(
                createdBy,
                AuditAction.CREATE,
                FinancialRecord.class.getSimpleName(),
                saved.getId(),
                buildPayload(saved),
                ipAddress
        );

        return new RecordCreateResult(FinancialRecordResponse.from(saved), false);
    }

    // ── Update ────────────────────────────────────────────────────────────────

    /**
     * Updates mutable fields of an existing financial record.
     *
     * <p>{@code createdBy} is fetched eagerly so {@link FinancialRecordResponse#from}
     * can safely access it with no session required.
     *
     * @param recordId    UUID of the record to update
     * @param amount      new amount (must be positive); {@code null} = no change
     * @param type        new type; {@code null} = no change
     * @param category    new category; {@code null} = no change
     * @param date        new date; {@code null} = no change
     * @param description new description; {@code null} = no change
     * @param actor       the user performing the update
     * @param ipAddress   originating request IP (may be {@code null})
     * @return {@link FinancialRecordResponse} DTO of the updated record
     * @throws ResourceNotFoundException               if no record with that id exists
     * @throws ObjectOptimisticLockingFailureException if a concurrent update collides
     */
    @Transactional
    public FinancialRecordResponse updateRecord(
            UUID       recordId,
            BigDecimal amount,
            RecordType type,
            String     category,
            LocalDate  date,
            String     description,
            User       actor,
            String     ipAddress
    ) {
        Assert.notNull(recordId, "recordId must not be null");
        Assert.notNull(actor,    "actor must not be null");

        FinancialRecord record = getRecordEntity(recordId);

        if (amount != null) {
            Assert.isTrue(amount.compareTo(BigDecimal.ZERO) > 0, "amount must be positive");
            record.setAmount(amount);
        }
        if (type        != null) record.setType(type);
        if (category    != null) {
            Assert.hasText(category, "category must not be blank");
            record.setCategory(category);
        }
        if (date        != null) record.setDate(date);
        if (description != null) record.setDescription(description);

        FinancialRecord saved = financialRecordRepository.save(record);
        log.info("Updated FinancialRecord [id={}, version={}]", saved.getId(), saved.getVersion());

        auditService.log(
                actor,
                AuditAction.UPDATE,
                FinancialRecord.class.getSimpleName(),
                saved.getId(),
                buildPayload(saved),
                ipAddress
        );

        return FinancialRecordResponse.from(saved);
    }

    // ── Soft delete ───────────────────────────────────────────────────────────

    /**
     * Soft-deletes a financial record by setting {@code deletedAt} to now.
     * Idempotent — calling this on an already-deleted record is a no-op.
     *
     * @param recordId  UUID of the record to delete
     * @param actor     the user performing the deletion
     * @param ipAddress originating request IP (may be {@code null})
     * @throws ResourceNotFoundException if no active record with that id exists
     */
    @Transactional
    public void softDeleteRecord(UUID recordId, User actor, String ipAddress) {
        Assert.notNull(recordId, "recordId must not be null");
        Assert.notNull(actor,    "actor must not be null");

        FinancialRecord record = getRecordEntity(recordId);

        if (record.getDeletedAt() != null) {
            log.debug("FinancialRecord [id={}] already soft-deleted — skipping", recordId);
            return;
        }

        record.setDeletedAt(Instant.now());
        financialRecordRepository.save(record);
        log.info("Soft-deleted FinancialRecord [id={}] by actor [id={}]", recordId, actor.getId());

        auditService.log(
                actor,
                AuditAction.DELETE,
                FinancialRecord.class.getSimpleName(),
                recordId,
                String.format("{\"deletedAt\":\"%s\"}", record.getDeletedAt()),
                ipAddress
        );
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    /**
     * Fetches a single active financial record by primary key.
     *
     * @param recordId the UUID of the record
     * @return {@link FinancialRecordResponse} DTO of the matching active record
     * @throws ResourceNotFoundException if no active record with that id exists
     */
    @Transactional(readOnly = true)
    public FinancialRecordResponse getRecordById(UUID recordId) {
        Assert.notNull(recordId, "recordId must not be null");
        return FinancialRecordResponse.from(getRecordEntity(recordId));
    }

    /**
     * Returns a paginated, filtered list of active financial records.
     *
     * @param filter   filter criteria (use {@code FinancialRecordFilter.builder().build()} for none)
     * @param pageable pagination and sort parameters
     * @return a {@link Page} of {@link FinancialRecordResponse} DTOs
     */
    @Transactional(readOnly = true)
    public Page<FinancialRecordResponse> getRecords(FinancialRecordFilter filter, Pageable pageable) {
        Assert.notNull(filter,   "filter must not be null");
        Assert.notNull(pageable, "pageable must not be null");

        return financialRecordRepository
                .findAll(FinancialRecordSpecification.from(filter), pageable)
                .map(FinancialRecordResponse::from);
    }

    // ── Internal entity access ────────────────────────────────────────────────

    /**
     * Internal helper that returns a raw {@link FinancialRecord} entity.
     * {@code createdBy} is loaded eagerly on the entity so no JOIN FETCH
     * or proxy initialization workaround is needed.
     *
     * @param recordId the UUID of the record
     * @return the matching active {@link FinancialRecord}
     * @throws ResourceNotFoundException if no active record with that id exists
     */
    FinancialRecord getRecordEntity(UUID recordId) {
        return financialRecordRepository.findById(recordId)
                .orElseThrow(() -> ResourceNotFoundException.forFinancialRecord(recordId));
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private String buildPayload(FinancialRecord r) {
        return String.format(
                "{\"id\":\"%s\",\"amount\":%s,\"type\":\"%s\",\"category\":\"%s\","
                + "\"date\":\"%s\",\"version\":%d}",
                r.getId(), r.getAmount(), r.getType(),
                r.getCategory(), r.getDate(), r.getVersion());
    }
}
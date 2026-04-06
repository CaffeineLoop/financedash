package com.finledger.service;

import com.finledger.dto.response.FinancialRecordResponse;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Wraps the result of {@link FinancialRecordService#createRecord}.
 *
 * <p>Carries a pre-mapped {@link FinancialRecordResponse} DTO (never a raw entity)
 * so the controller can serialize it without an open Hibernate session.
 */
@Getter
@RequiredArgsConstructor
public class RecordCreateResult {

    /** The mapped DTO — safe to serialize outside a transaction. */
    private final FinancialRecordResponse record;

    /** {@code true} if the idempotency key was already used (replay). */
    private final boolean alreadyExisted;
}
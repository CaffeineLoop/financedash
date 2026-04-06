package com.finledger.service;

import com.finledger.entity.enums.RecordType;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Immutable filter criteria passed to
 * {@link FinancialRecordService#getRecords(FinancialRecordFilter, org.springframework.data.domain.Pageable)}.
 *
 * <p>All fields are optional — null means "no filter on this dimension".
 * The service converts non-null fields into {@code Specification} predicates
 * that are AND-combined before the query is executed.
 */
@Value
@Builder
public class FinancialRecordFilter {

    /** Restrict to records on or after this date (inclusive). */
    LocalDate dateFrom;

    /** Restrict to records on or before this date (inclusive). */
    LocalDate dateTo;

    /** Restrict to a specific record type (INCOME or EXPENSE). */
    RecordType type;

    /** Restrict to a specific category string (exact match). */
    String category;

    /** Restrict to records created by a specific user. */
    UUID createdByUserId;
}

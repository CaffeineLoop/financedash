package com.finledger.dto.response;

import com.finledger.entity.FinancialRecord;
import com.finledger.entity.enums.RecordType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Outbound representation of a {@link FinancialRecord}.
 *
 * <p>Exposes {@code createdByEmail} instead of the full {@link com.finledger.entity.User}
 * object to keep the response flat and avoid triggering lazy-load proxies during
 * serialization.
 */
@Value
@Builder
public class FinancialRecordResponse {

    UUID        id;
    BigDecimal  amount;
    RecordType  type;
    String      category;
    LocalDate   date;
    String      description;
    String      idempotencyKey;
    String      createdByEmail;
    Long        version;
    Instant     createdAt;
    Instant     updatedAt;

    /** Maps a {@link FinancialRecord} entity to this response DTO. */
    public static FinancialRecordResponse from(FinancialRecord record) {
        return FinancialRecordResponse.builder()
                .id(record.getId())
                .amount(record.getAmount())
                .type(record.getType())
                .category(record.getCategory())
                .date(record.getDate())
                .description(record.getDescription())
                .idempotencyKey(record.getIdempotencyKey())
                .createdByEmail(record.getCreatedBy() != null
                        ? record.getCreatedBy().getEmail() : null)
                .version(record.getVersion() != null ? record.getVersion().longValue() : null)
                .createdAt(record.getCreatedAt())
                .updatedAt(record.getUpdatedAt())
                .build();
    }
}

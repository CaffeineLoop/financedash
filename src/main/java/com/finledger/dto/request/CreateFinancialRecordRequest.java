package com.finledger.dto.request;

import com.finledger.entity.enums.RecordType;
import jakarta.validation.constraints.*;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Inbound payload for creating a new financial record.
 *
 * <p>The {@code idempotencyKey} is sourced from the HTTP header
 * {@code Idempotency-Key}, not from this body — the controller injects it
 * separately and passes it to the service.
 */
@Value
public class CreateFinancialRecordRequest {

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.0001", message = "Amount must be greater than zero")
    @Digits(integer = 15, fraction = 4, message = "Amount must have at most 15 integer digits and 4 decimal places")
    BigDecimal amount;

    @NotNull(message = "Type is required")
    RecordType type;

    @NotBlank(message = "Category is required")
    @Size(max = 100, message = "Category must not exceed 100 characters")
    String category;

    @NotNull(message = "Date is required")
    LocalDate date;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    String description;
}

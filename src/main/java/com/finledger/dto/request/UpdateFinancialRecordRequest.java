package com.finledger.dto.request;

import com.finledger.entity.enums.RecordType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Inbound payload for updating an existing financial record.
 *
 * <p>All fields are optional — only non-null values are applied (patch semantics).
 * At least one field must be provided; this is validated in the controller.
 */
@Value
public class UpdateFinancialRecordRequest {

    @DecimalMin(value = "0.0001", message = "Amount must be greater than zero")
    @Digits(integer = 15, fraction = 4, message = "Amount must have at most 15 integer digits and 4 decimal places")
    BigDecimal amount;

    RecordType type;

    @Size(max = 100, message = "Category must not exceed 100 characters")
    String category;

    LocalDate date;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    String description;
}

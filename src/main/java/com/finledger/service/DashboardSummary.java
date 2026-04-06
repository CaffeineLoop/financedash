package com.finledger.service;

import com.finledger.repository.projection.CategoryTotal;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.util.List;

/**
 * Immutable snapshot of the financial dashboard aggregates.
 *
 * <p>Returned by {@link DashboardService#getSummary()} and intended for
 * serialization into a REST response DTO at the controller layer.
 */
@Value
@Builder
public class DashboardSummary {

    /** Sum of all active INCOME records. Never {@code null}; defaults to zero. */
    BigDecimal totalIncome;

    /** Sum of all active EXPENSE records. Never {@code null}; defaults to zero. */
    BigDecimal totalExpense;

    /**
     * Net balance: {@code totalIncome − totalExpense}.
     * Positive = net income; negative = net deficit.
     */
    BigDecimal netBalance;

    /**
     * Per-category breakdown for all active records.
     * Each entry carries category name, type (INCOME/EXPENSE), and total amount.
     */
    List<CategoryTotal> categoryTotals;
}

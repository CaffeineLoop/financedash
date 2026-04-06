package com.finledger.service;

import com.finledger.repository.FinancialRecordRepository;
import com.finledger.repository.projection.CategoryTotal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Computes aggregated financial metrics for the FinLedger dashboard.
 *
 * <p>All methods are read-only — no state is mutated and no audit entries are
 * written. The {@code readOnly = true} hint allows Spring to optimise the
 * underlying JDBC connection and prevents accidental writes.
 *
 * <p>Soft-deleted records are excluded automatically by the
 * {@code @SQLRestriction("deleted_at IS NULL")} annotation on
 * {@link com.finledger.entity.FinancialRecord} — no filtering needed here.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final FinancialRecordRepository financialRecordRepository;

    // ── Full summary ──────────────────────────────────────────────────────────

    /**
     * Returns a complete dashboard snapshot in a single logical read transaction.
     *
     * <p>All four aggregation queries run inside one transaction so that the numbers
     * are consistent with each other — a record committed between two separate
     * calls would otherwise skew totals vs. category breakdowns.
     *
     * @return {@link DashboardSummary} containing income, expense, net balance,
     *         and per-category totals
     */
    @Transactional(readOnly = true)
    public DashboardSummary getSummary() {
        BigDecimal totalIncome  = getTotalIncome();
        BigDecimal totalExpense = getTotalExpense();
        BigDecimal netBalance   = totalIncome.subtract(totalExpense);

        List<CategoryTotal> categoryTotals = getCategoryTotals();

        log.debug("Dashboard summary: income={}, expense={}, net={}",
                totalIncome, totalExpense, netBalance);

        return DashboardSummary.builder()
                .totalIncome(totalIncome)
                .totalExpense(totalExpense)
                .netBalance(netBalance)
                .categoryTotals(categoryTotals)
                .build();
    }

    // ── Individual metrics ────────────────────────────────────────────────────

    /**
     * Returns the sum of all active INCOME records.
     *
     * <p>Guaranteed non-null — returns {@link BigDecimal#ZERO} when no income
     * records exist (handled by {@code COALESCE} in the repository query).
     *
     * @return total income, never {@code null}
     */
    @Transactional(readOnly = true)
    public BigDecimal getTotalIncome() {
        BigDecimal result = financialRecordRepository.sumTotalIncome();
        return result != null ? result : BigDecimal.ZERO;
    }

    /**
     * Returns the sum of all active EXPENSE records.
     *
     * <p>Guaranteed non-null.
     *
     * @return total expenses, never {@code null}
     */
    @Transactional(readOnly = true)
    public BigDecimal getTotalExpense() {
        BigDecimal result = financialRecordRepository.sumTotalExpense();
        return result != null ? result : BigDecimal.ZERO;
    }

    /**
     * Returns the net balance: total income minus total expenses.
     *
     * <p>A positive value indicates a net surplus; a negative value indicates
     * a net deficit.
     *
     * @return net balance (may be negative)
     */
    @Transactional(readOnly = true)
    public BigDecimal getNetBalance() {
        return getTotalIncome().subtract(getTotalExpense());
    }

    /**
     * Returns the per-category breakdown across all active records, for both
     * INCOME and EXPENSE types, ordered by category name ascending.
     *
     * @return list of {@link CategoryTotal} projections; empty list if no records exist
     */
    @Transactional(readOnly = true)
    public List<CategoryTotal> getCategoryTotals() {
        return financialRecordRepository.sumByCategory();
    }
}

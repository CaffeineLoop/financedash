package com.finledger.repository.projection;

import com.finledger.entity.enums.RecordType;

import java.math.BigDecimal;

/**
 * Spring Data projection interface for category-wise aggregation results.
 *
 * <p>Spring Data JPA maps each column alias in the {@code SELECT} clause
 * to the matching getter on this interface — no manual {@code Object[]} casting
 * or DTO constructor queries required.
 *
 * <p>Getters must exactly match the aliases used in the JPQL {@code SELECT}:
 * <pre>
 *   SELECT r.category AS category, r.type AS type, SUM(r.amount) AS total
 * </pre>
 *
 * @see com.finledger.repository.FinancialRecordRepository#sumByCategory()
 * @see com.finledger.repository.FinancialRecordRepository#sumByCategoryAndType
 */
public interface CategoryTotal {

    /** The financial category label (e.g. "Payroll", "Infrastructure"). */
    String getCategory();

    /** Whether the total represents income or expense. */
    RecordType getType();

    /** Sum of all active record amounts in this category + type combination. */
    BigDecimal getTotal();
}

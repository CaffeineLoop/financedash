package com.finledger.repository;

import com.finledger.entity.FinancialRecord;
import com.finledger.entity.enums.RecordType;
import com.finledger.repository.projection.CategoryTotal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FinancialRecordRepository
        extends JpaRepository<FinancialRecord, UUID>,
                JpaSpecificationExecutor<FinancialRecord> {

    // ── Idempotency ───────────────────────────────────────────────────────────

    @Query("SELECT fr FROM FinancialRecord fr JOIN FETCH fr.createdBy WHERE fr.idempotencyKey = :key")
    Optional<FinancialRecord> findByIdempotencyKey(String key);

    // ── Single record with createdBy eagerly loaded ───────────────────────────

    @Query("SELECT fr FROM FinancialRecord fr JOIN FETCH fr.createdBy WHERE fr.id = :id")
    Optional<FinancialRecord> findByIdWithCreatedBy(@Param("id") UUID id);

    // ── Aggregations ──────────────────────────────────────────────────────────

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0)
            FROM   FinancialRecord r
            WHERE  r.type = :#{T(com.finledger.entity.enums.RecordType).INCOME}
            """)
    BigDecimal sumTotalIncome();

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0)
            FROM   FinancialRecord r
            WHERE  r.type = :#{T(com.finledger.entity.enums.RecordType).EXPENSE}
            """)
    BigDecimal sumTotalExpense();

    @Query("""
            SELECT r.category   AS category,
                   r.type       AS type,
                   SUM(r.amount) AS total
            FROM   FinancialRecord r
            GROUP BY r.category, r.type
            ORDER BY r.category ASC
            """)
    List<CategoryTotal> sumByCategory();

    @Query("""
            SELECT r.category    AS category,
                   r.type        AS type,
                   SUM(r.amount) AS total
            FROM   FinancialRecord r
            WHERE  r.type = :type
            GROUP BY r.category, r.type
            ORDER BY total DESC
            """)
    List<CategoryTotal> sumByCategoryAndType(@Param("type") RecordType type);
}
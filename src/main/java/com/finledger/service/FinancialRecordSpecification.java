package com.finledger.service;

import com.finledger.entity.FinancialRecord;
import com.finledger.entity.enums.RecordType;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.UUID;

public final class FinancialRecordSpecification {

    private FinancialRecordSpecification() {}

    /**
     * Always AND-ed in. Explicitly guards against deleted records inside
     * the Criteria tree. Required because Hibernate 6 + @SQLRestriction
     * + Specification predicates interact incorrectly — the @SQLRestriction
     * can swallow Criteria WHERE predicates when a JOIN is present.
     * Having deletedAt IS NULL inside the Criteria tree forces Hibernate
     * to keep all predicates together in one WHERE clause.
     */
    public static Specification<FinancialRecord> isNotDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    public static Specification<FinancialRecord> dateFrom(LocalDate from) {
        return (root, query, cb) ->
                from == null ? cb.conjunction()
                             : cb.greaterThanOrEqualTo(root.get("date"), from);
    }

    public static Specification<FinancialRecord> dateTo(LocalDate to) {
        return (root, query, cb) ->
                to == null ? cb.conjunction()
                           : cb.lessThanOrEqualTo(root.get("date"), to);
    }

    public static Specification<FinancialRecord> hasType(RecordType type) {
        return (root, query, cb) ->
                type == null ? cb.conjunction()
                             : cb.equal(root.get("type"), type);
    }

    public static Specification<FinancialRecord> hasCategory(String category) {
        return (root, query, cb) ->
                (category == null || category.isBlank())
                        ? cb.conjunction()
                        : cb.equal(root.get("category"), category);
    }

    public static Specification<FinancialRecord> createdBy(UUID userId) {
        return (root, query, cb) -> {
            if (userId == null) return cb.conjunction();

            boolean isCountQuery = Long.class.equals(query.getResultType())
                                || long.class.equals(query.getResultType());
            if (!isCountQuery) {
                query.distinct(true);
            }

            Join<Object, Object> createdByJoin = root.join("createdBy", JoinType.LEFT);
            return cb.equal(createdByJoin.get("id"), userId);
        };
    }

    /**
     * Builds a composite Specification from a FinancialRecordFilter.
     * isNotDeleted() is always prepended to anchor the Criteria WHERE
     * clause and prevent Hibernate 6 from dropping other predicates.
     */
    public static Specification<FinancialRecord> from(FinancialRecordFilter filter) {
        return Specification
                .where(isNotDeleted())               // ← anchors the WHERE clause
                .and(dateFrom(filter.getDateFrom()))
                .and(dateTo(filter.getDateTo()))
                .and(hasType(filter.getType()))
                .and(hasCategory(filter.getCategory()))
                .and(createdBy(filter.getCreatedByUserId()));
    }
}
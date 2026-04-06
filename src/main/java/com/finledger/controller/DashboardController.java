package com.finledger.controller;

import com.finledger.repository.projection.CategoryTotal;
import com.finledger.service.DashboardService;
import com.finledger.service.DashboardSummary;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for financial aggregation and reporting.
 *
 * <h3>RBAC summary</h3>
 * <ul>
 *   <li>{@code ADMIN}   — full access</li>
 *   <li>{@code ANALYST} — full access</li>
 *   <li>{@code VIEWER}  — no access (403)</li>
 * </ul>
 *
 * <p>All endpoints are read-only — no state is mutated here.
 */
@Slf4j
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'ANALYST')")
public class DashboardController {

    private final DashboardService dashboardService;

    /**
     * Returns the complete financial summary in a single response.
     *
     * <p>All four aggregation queries run inside one read transaction so the
     * figures are consistent with each other (same point-in-time snapshot).
     *
     * <pre>
     * GET /api/dashboard/summary
     *
     * 200 OK
     * {
     *   "totalIncome":     125000.0000,
     *   "totalExpense":     87500.0000,
     *   "netBalance":       37500.0000,
     *   "categoryTotals": [
     *     { "category": "Consulting", "type": "INCOME",  "total": 75000.0000 },
     *     { "category": "Payroll",    "type": "EXPENSE", "total": 60000.0000 }
     *   ]
     * }
     * </pre>
     *
     * @return {@link DashboardSummary} containing total income, total expense,
     *         net balance, and the full per-category breakdown
     */
    @GetMapping("/summary")
    public ResponseEntity<DashboardSummary> getSummary() {
        log.debug("Fetching dashboard summary");
        return ResponseEntity.ok(dashboardService.getSummary());
    }

    /**
     * Returns only the per-category totals, broken down by record type.
     *
     * <p>Useful for chart/visualisation endpoints that only need the
     * category breakdown without the headline figures.
     *
     * <pre>
     * GET /api/dashboard/categories
     *
     * 200 OK
     * [
     *   { "category": "Consulting",    "type": "INCOME",  "total": 75000.0000 },
     *   { "category": "Infrastructure","type": "EXPENSE", "total": 27500.0000 },
     *   { "category": "Payroll",       "type": "EXPENSE", "total": 60000.0000 }
     * ]
     * </pre>
     *
     * @return list of {@link CategoryTotal} projections ordered by category name;
     *         empty list if no active records exist
     */
    @GetMapping("/categories")
    public ResponseEntity<List<CategoryTotal>> getCategoryTotals() {
        log.debug("Fetching category totals");
        return ResponseEntity.ok(dashboardService.getCategoryTotals());
    }
}

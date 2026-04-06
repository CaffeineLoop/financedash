package com.finledger.controller;

import com.finledger.dto.request.CreateFinancialRecordRequest;
import com.finledger.dto.request.UpdateFinancialRecordRequest;
import com.finledger.dto.response.FinancialRecordResponse;
import com.finledger.dto.response.PageResponse;
import com.finledger.entity.User;
import com.finledger.entity.enums.RecordType;
import com.finledger.service.FinancialRecordFilter;
import com.finledger.service.FinancialRecordService;
import com.finledger.service.RecordCreateResult;
import com.finledger.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.util.function.Function;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

/**
 * REST endpoints for financial record management.
 *
 * <h3>RBAC summary</h3>
 * <ul>
 *   <li>{@code ADMIN}   — create, read, update, soft-delete</li>
 *   <li>{@code ANALYST} — read only</li>
 *   <li>{@code VIEWER}  — read only</li>
 * </ul>
 *
 * <h3>Idempotency</h3>
 * <p>POST requires an {@code Idempotency-Key} header. If a record with the same
 * key already exists it is returned immediately with {@code 200 OK} instead of
 * {@code 201 Created}, allowing safe client retries.
 *
 * <h3>Layering contract</h3>
 * <p>This controller never receives raw JPA entities. All service methods return
 * DTOs mapped inside their transaction boundaries, so no Hibernate session is
 * required at this layer.
 */
@Slf4j
@RestController
@RequestMapping("/records")
@RequiredArgsConstructor
public class FinancialRecordController {

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final FinancialRecordService financialRecordService;
    private final UserService            userService;

    // ── Create ────────────────────────────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FinancialRecordResponse> createRecord(
            @Valid @RequestBody CreateFinancialRecordRequest body,
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @AuthenticationPrincipal UserDetails principal,
            HttpServletRequest httpRequest
    ) {
        log.info("Creating record: type={}, category={}, key={}",
                body.getType(), body.getCategory(), idempotencyKey);

        User actor = userService.getUserByEmail(principal.getUsername());

        RecordCreateResult result = financialRecordService.createRecord(
                body.getAmount(),
                body.getType(),
                body.getCategory(),
                body.getDate(),
                body.getDescription(),
                idempotencyKey,
                actor,
                getClientIp(httpRequest)
        );

        // result.getRecord() is already a DTO — no entity access here
        if (result.isAlreadyExisted()) {
            return ResponseEntity.ok(result.getRecord());
        }

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(result.getRecord().getId())
                .toUri();

        return ResponseEntity.created(location).body(result.getRecord());
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST', 'VIEWER')")
    public ResponseEntity<PageResponse<FinancialRecordResponse>> listRecords(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,

            @RequestParam(required = false) RecordType type,
            @RequestParam(required = false) String     category,

            @PageableDefault(size = 20, sort = "date") Pageable pageable
    ) {
        FinancialRecordFilter filter = FinancialRecordFilter.builder()
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .type(type)
                .category(category)
                .build();

        // Service returns Page<FinancialRecordResponse> — no entity escapes the service
        Page<FinancialRecordResponse> page = financialRecordService.getRecords(filter, pageable);

        return ResponseEntity.ok(PageResponse.from(page, Function.identity()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST', 'VIEWER')")
    public ResponseEntity<FinancialRecordResponse> getRecord(@PathVariable UUID id) {
        // Service returns DTO — no raw entity, no session needed here
        return ResponseEntity.ok(financialRecordService.getRecordById(id));
    }

    // ── Update ────────────────────────────────────────────────────────────────

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FinancialRecordResponse> updateRecord(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateFinancialRecordRequest body,
            @AuthenticationPrincipal UserDetails principal,
            HttpServletRequest httpRequest
    ) {
        log.info("Updating record id={}", id);

        User actor = userService.getUserByEmail(principal.getUsername());

        // Service returns DTO mapped inside the transaction — no LazyInitializationException
        FinancialRecordResponse response = financialRecordService.updateRecord(
                id,
                body.getAmount(),
                body.getType(),
                body.getCategory(),
                body.getDate(),
                body.getDescription(),
                actor,
                getClientIp(httpRequest)
        );

        return ResponseEntity.ok(response);
    }

    // ── Soft Delete ───────────────────────────────────────────────────────────

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteRecord(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal,
            HttpServletRequest httpRequest
    ) {
        log.info("Soft-deleting record id={}", id);

        User actor = userService.getUserByEmail(principal.getUsername());
        financialRecordService.softDeleteRecord(id, actor, getClientIp(httpRequest));

        return ResponseEntity.noContent().build();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
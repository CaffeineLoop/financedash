package com.finledger.entity.enums;

/**
 * Hierarchical RBAC roles for FinLedger users.
 *
 * <p>Privilege order (highest → lowest): ADMIN → ANALYST → VIEWER
 */
public enum Role {

    /** Full system access: user management, all records, configuration. */
    ADMIN,

    /** Read/write access to financial records; no user management. */
    ANALYST,

    /** Read-only access to financial records. */
    VIEWER
}

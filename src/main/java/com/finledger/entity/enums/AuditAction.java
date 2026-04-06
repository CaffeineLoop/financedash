package com.finledger.entity.enums;

/**
 * The type of mutation recorded in an {@link com.finledger.entity.AuditLog} entry.
 */
public enum AuditAction {

    /** A new entity was persisted. */
    CREATE,

    /** An existing entity was modified. */
    UPDATE,

    /** An entity was removed (hard or soft delete). */
    DELETE
}

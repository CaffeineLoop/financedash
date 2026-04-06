package com.finledger.entity.enums;

/**
 * Lifecycle status of a {@link com.finledger.entity.User} account.
 */
public enum UserStatus {

    /** Account is active and can authenticate. */
    ACTIVE,

    /** Account has been deactivated; login is denied. */
    INACTIVE
}

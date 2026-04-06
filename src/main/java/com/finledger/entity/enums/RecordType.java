package com.finledger.entity.enums;

/**
 * Classifies whether a {@link com.finledger.entity.FinancialRecord} represents
 * money coming in or going out.
 */
public enum RecordType {

    /** Money received / revenue. */
    INCOME,

    /** Money spent / cost. */
    EXPENSE
}

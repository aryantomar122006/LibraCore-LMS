package com.library.model;

/**
 * Status of a library book loan transaction.
 */
public enum LoanStatus {
    ISSUED("Issued"),
    OVERDUE("Overdue"),
    RETURNED("Returned");

    private final String displayLabel;

    LoanStatus(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    @Override
    public String toString() {
        return displayLabel;
    }
}

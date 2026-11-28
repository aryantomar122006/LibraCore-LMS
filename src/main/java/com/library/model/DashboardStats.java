package com.library.model;

/**
 * Immutable Java 21 record holding live statistics for the Dashboard.
 */
public record DashboardStats(
        int totalBookTitles,
        int totalBookCopies,
        int availableBookCopies,
        int totalMembers,
        int activeLoans,
        int overdueLoans,
        double totalFinesCollected
) {
}

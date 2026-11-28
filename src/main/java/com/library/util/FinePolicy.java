package com.library.util;

/**
 * Strategy interface for calculating overdue book fines.
 * Demonstrates abstraction and polymorphism across membership categories.
 */
public interface FinePolicy {

    /**
     * Calculates the overdue fine amount.
     *
     * @param overdueDays number of days past the due date
     * @param dailyRate   base fine rate per day
     * @return calculated fine amount (>= 0)
     */
    double calculateFine(long overdueDays, double dailyRate);

    String getDescription();
}

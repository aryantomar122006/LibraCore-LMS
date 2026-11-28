package com.library.util;

/**
 * Standard fine policy charging every overdue day at the daily rate.
 */
public class StandardFinePolicy implements FinePolicy {

    @Override
    public double calculateFine(long overdueDays, double dailyRate) {
        if (overdueDays <= 0 || dailyRate <= 0) {
            return 0.0;
        }
        return overdueDays * dailyRate;
    }

    @Override
    public String getDescription() {
        return "Standard daily fine (no grace period)";
    }
}

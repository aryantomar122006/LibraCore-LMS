package com.library.model;

import com.library.util.FinePolicy;
import com.library.util.GracePeriodFinePolicy;
import com.library.util.StandardFinePolicy;

/**
 * Rich enum demonstrating polymorphic borrowing rules and fine policies per member role.
 */
public enum MembershipType {

    STUDENT("Student", 3, 14, 5.0, new StandardFinePolicy()),
    FACULTY("Faculty", 6, 30, 2.0, new GracePeriodFinePolicy(2));

    private final String displayName;
    private final int maxBooksAllowed;
    private final int loanDurationDays;
    private final double dailyFineRate;
    private final FinePolicy finePolicy;

    MembershipType(String displayName,
                   int maxBooksAllowed,
                   int loanDurationDays,
                   double dailyFineRate,
                   FinePolicy finePolicy) {
        this.displayName = displayName;
        this.maxBooksAllowed = maxBooksAllowed;
        this.loanDurationDays = loanDurationDays;
        this.dailyFineRate = dailyFineRate;
        this.finePolicy = finePolicy;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getMaxBooksAllowed() {
        return maxBooksAllowed;
    }

    public int getLoanDurationDays() {
        return loanDurationDays;
    }

    public double getDailyFineRate() {
        return dailyFineRate;
    }

    public FinePolicy getFinePolicy() {
        return finePolicy;
    }

    public double calculateFine(long overdueDays) {
        return finePolicy.calculateFine(overdueDays, dailyFineRate);
    }

    @Override
    public String toString() {
        return displayName + " (Max " + maxBooksAllowed + " books, " + loanDurationDays + " days)";
    }
}

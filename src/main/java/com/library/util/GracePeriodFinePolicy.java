package com.library.util;

/**
 * Fine policy granting a fixed grace period before daily charges begin.
 */
public class GracePeriodFinePolicy implements FinePolicy {

    private final int graceDays;

    public GracePeriodFinePolicy(int graceDays) {
        this.graceDays = ValidationUtil.requireNonNegative(graceDays, "Grace days");
    }

    @Override
    public double calculateFine(long overdueDays, double dailyRate) {
        long chargeableDays = overdueDays - graceDays;
        if (chargeableDays <= 0 || dailyRate <= 0) {
            return 0.0;
        }
        return chargeableDays * dailyRate;
    }

    @Override
    public String getDescription() {
        return graceDays + "-day grace period before daily fine";
    }
}

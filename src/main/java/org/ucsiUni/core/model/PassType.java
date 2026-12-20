package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Travel pass type with fee and validity period.
 */
public enum PassType {
    DAILY(new BigDecimal("2.00"), 1),
    WEEKLY(new BigDecimal("10.00"), 7),
    MONTHLY(new BigDecimal("35.00"), 30),
    STUDENT(new BigDecimal("20.00"), 30);

    private final BigDecimal fee;
    private final int validityDays;

    PassType(BigDecimal fee, int validityDays) {
        this.fee = fee.setScale(2, RoundingMode.HALF_UP);
        this.validityDays = validityDays;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public int getValidityDays() {
        return validityDays;
    }
}
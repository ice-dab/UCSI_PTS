package org.ucsiUni.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Utility class for handling money amounts in RM.
 */
public final class Money {

    private Money() {
        // prevent instantiation
    }

    /** Screen format with a space ("RM 2.50"); {@link #format} stays compact for messages. */
    public static String display(BigDecimal amount) {
        return "RM " + amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static String format(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("amount cannot be null");
        }
        return "RM" + amount.setScale(2, RoundingMode.HALF_UP);
    }
}
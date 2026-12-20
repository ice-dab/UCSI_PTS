package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Represents a travel pass with balance and expiry.
 */
public class TravelPass {

    private final String passId;
    private final PassType passType;
    private BigDecimal balance;
    private LocalDate expiryDate;
    private final String passengerId;

    public TravelPass(String passId, PassType passType, BigDecimal balance,
                      LocalDate expiryDate, String passengerId) {
        this.passId = Objects.requireNonNull(passId);
        this.passType = Objects.requireNonNull(passType);
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("balance cannot be negative");
        }
        this.balance = balance;
        this.expiryDate = Objects.requireNonNull(expiryDate);
        this.passengerId = Objects.requireNonNull(passengerId);
    }

    /**
     * Attempts to deduct fare from the balance.
     * Returns false if balance is insufficient or pass is expired.
     */
    public boolean deductFare(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        if (isExpired()) {
            return false;
        }
        if (balance.compareTo(amount) < 0) {
            return false;
        }
        balance = balance.subtract(amount);
        return true;
    }

    public void topUp(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        balance = balance.add(amount);
    }

    public boolean isExpired() {
        return expiryDate.isBefore(LocalDate.now());
    }

    public String getPassId() {
        return passId;
    }

    public PassType getPassType() {
        return passType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public String getPassengerId() {
        return passengerId;
    }
}
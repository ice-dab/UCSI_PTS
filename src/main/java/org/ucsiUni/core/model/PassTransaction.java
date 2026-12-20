package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

public class PassTransaction {

    private final String id;
    private final String passId;
    private final PassTransactionType type;
    private final BigDecimal amount;
    private final BigDecimal balanceAfter;
    private final LocalDateTime createdAt;
    private boolean voided;

    public PassTransaction(String id, String passId, PassTransactionType type,
                          BigDecimal amount, BigDecimal balanceAfter, LocalDateTime createdAt) {
        this.id = Objects.requireNonNull(id);
        this.passId = Objects.requireNonNull(passId);
        this.type = Objects.requireNonNull(type);
        this.amount = Objects.requireNonNull(amount);
        this.balanceAfter = Objects.requireNonNull(balanceAfter);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.voided = false;
    }

    public String getId() { return id; }
    public String getPassId() { return passId; }
    public PassTransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isVoided() { return voided; }
    public void setVoided(boolean voided) { this.voided = voided; }
}

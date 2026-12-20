package org.ucsiUni.core.service;

import org.ucsiUni.core.model.PassTransaction;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.infrastructure.dao.PassTransactionDao;
import org.ucsiUni.infrastructure.dao.TravelPassDao;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;
import org.ucsiUni.security.Session;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.shared.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * M1 Pass: buy/renew, top up, and transaction history. Payment is simulated
 * (recorded in the tx trail, no gateway).
 */
public class PassService {

    public static final BigDecimal MIN_TOPUP = new BigDecimal("5.00");
    public static final BigDecimal MAX_TOPUP = new BigDecimal("500.00");

    private final Database database;
    private final TravelPassDao travelPassDao;
    private final PassTransactionDao passTransactionDao;

    public PassService(Database database) {
        this.database = database;
        this.travelPassDao = new TravelPassDao(database);
        this.passTransactionDao = new PassTransactionDao(database);
    }

    public TravelPass buyPass(Session session, PassType passType) {
        return buyOrRenew(session, passType);
    }

    public TravelPass renewPass(Session session, PassType passType) {
        return buyOrRenew(session, passType);
    }

    private TravelPass buyOrRenew(Session session, PassType passType) {
        Passenger passenger = session.requirePassenger();
        if (passType == null) {
            throw new ValidationException("Please choose a pass type.");
        }
        // Simulated payment: in production this is where a PSP redirect/charge would happen.
        // Here the fee is recorded as a PURCHASE transaction and the pass validity starts now.
        long passengerId = DaoBase.parseId(passenger.getPassengerId(), "Passenger id");
        BigDecimal fee = passType.getFee();
        LocalDate expiry = LocalDate.now().plusDays(passType.getValidityDays());
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                TravelPass existing = travelPassDao.findByPassengerId(connection, passengerId);
                long passId;
                BigDecimal balanceAfter;
                if (existing == null) {
                    balanceAfter = fee;
                    passId = travelPassDao.insert(connection, passengerId, passType, balanceAfter, expiry);
                } else {
                    passId = DaoBase.parseId(existing.getPassId(), "Pass id");
                    balanceAfter = existing.getBalance();
                    travelPassDao.updateTypeAndExpiry(connection, passId, passType, expiry);
                }
                passTransactionDao.insert(connection, passId, PassTransactionType.PURCHASE, fee,
                        balanceAfter);
                connection.commit();
                TravelPass pass = travelPassDao.findByPassengerId(connection, passengerId);
                passenger.setTravelPass(pass);
                return pass;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Pass purchase failed. Please try again.", e);
        }
    }

    public TravelPass topUp(Session session, BigDecimal amount) {
        Passenger passenger = session.requirePassenger();
        TravelPass pass = passenger.getTravelPass();
        if (pass == null) {
            throw new AppException("You do not have a travel pass yet. Buy a pass first.");
        }
        if (amount == null) {
            throw new ValidationException("Top-up amount is required.");
        }
        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(MIN_TOPUP) < 0 || normalized.compareTo(MAX_TOPUP) > 0) {
            throw new ValidationException("Top-up must be between RM5.00 and RM500.00 per transaction.");
        }
        long passId = DaoBase.parseId(pass.getPassId(), "Pass id");
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                TravelPass current = travelPassDao.findByPassengerId(connection,
                        DaoBase.parseId(passenger.getPassengerId(), "Passenger id"));
                if (current == null) {
                    throw new AppException("You do not have a travel pass yet. Buy a pass first.");
                }
                BigDecimal newBalance = current.getBalance().add(normalized);
                travelPassDao.updateBalance(connection, passId, newBalance);
                passTransactionDao.insert(connection, passId, PassTransactionType.TOPUP, normalized,
                        newBalance);
                connection.commit();
                TravelPass updated = travelPassDao.findByPassengerId(connection,
                        DaoBase.parseId(passenger.getPassengerId(), "Passenger id"));
                passenger.setTravelPass(updated);
                return updated;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Top-up failed. Please try again.", e);
        }
    }

    public List<PassTransaction> transactionHistory(Session session) {
        Passenger passenger = session.requirePassenger();
        TravelPass pass = passenger.getTravelPass();
        if (pass == null) {
            return List.of();
        }
        return passTransactionDao.findByPassId(DaoBase.parseId(pass.getPassId(), "Pass id"));
    }

    public List<PassTransaction> transactionHistory(Session session, PassTransactionType type) {
        Passenger passenger = session.requirePassenger();
        TravelPass pass = passenger.getTravelPass();
        if (pass == null || type == null) {
            return List.of();
        }
        return passTransactionDao.findByPassIdAndType(DaoBase.parseId(pass.getPassId(), "Pass id"), type);
    }
}

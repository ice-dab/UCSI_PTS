package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Access to travel_passes (one pass per passenger). */
public class TravelPassDao extends DaoBase {

    public TravelPassDao(Database database) {
        super(database);
    }

    public TravelPass findByPassengerId(Connection connection, long passengerId) {
        return queryOne(connection,
                "SELECT id, passenger_id, pass_type, balance, expiry_date FROM travel_passes "
                        + "WHERE passenger_id = ?",
                rs -> mapRow(rs), passengerId);
    }

    public TravelPass findById(Connection connection, long passId) {
        return queryOne(connection,
                "SELECT id, passenger_id, pass_type, balance, expiry_date FROM travel_passes WHERE id = ?",
                rs -> mapRow(rs), passId);
    }

    public long insert(Connection connection, long passengerId, PassType passType,
                       BigDecimal balance, LocalDate expiryDate) {
        return insert(connection,
                "INSERT INTO travel_passes (passenger_id, pass_type, balance, expiry_date, created_at) "
                        + "VALUES (?, ?, ?, ?, ?)",
                passengerId, passType.name(), balance, expiryDate, LocalDateTime.now());
    }

    public void updateBalance(Connection connection, long passId, BigDecimal balance) {
        update(connection, "UPDATE travel_passes SET balance = ? WHERE id = ?", balance, passId);
    }

    public void updateTypeAndExpiry(Connection connection, long passId, PassType passType,
                                    LocalDate expiryDate) {
        update(connection,
                "UPDATE travel_passes SET pass_type = ?, expiry_date = ? WHERE id = ?",
                passType.name(), expiryDate, passId);
    }

    public TravelPass mapRow(ResultSet rs) throws SQLException {
        return new TravelPass(
                id(rs.getLong("id")),
                PassType.valueOf(rs.getString("pass_type")),
                rs.getBigDecimal("balance"),
                rs.getDate("expiry_date").toLocalDate(),
                id(rs.getLong("passenger_id")));
    }
}

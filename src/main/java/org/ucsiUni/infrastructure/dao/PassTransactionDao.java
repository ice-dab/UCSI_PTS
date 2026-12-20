package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.PassTransaction;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/** Access to pass_transactions (audit trail of every balance change). */
public class PassTransactionDao extends DaoBase {

    public PassTransactionDao(Database database) {
        super(database);
    }

    public List<PassTransaction> findByPassId(long passId) {
        try (Connection connection = database.getConnection()) {
            return findByPassId(connection, passId);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<PassTransaction> findByPassId(Connection connection, long passId) {
        return query(connection,
                "SELECT id, pass_id, tx_type, amount, balance_after, created_at FROM pass_transactions "
                        + "WHERE pass_id = ? ORDER BY created_at, id",
                rs -> mapRow(rs), passId);
    }

    public List<PassTransaction> findByPassIdAndType(long passId, PassTransactionType type) {
        try (Connection connection = database.getConnection()) {
            return query(connection,
                    "SELECT id, pass_id, tx_type, amount, balance_after, created_at FROM pass_transactions "
                            + "WHERE pass_id = ? AND tx_type = ? ORDER BY created_at, id",
                    rs -> mapRow(rs), passId, type.name());
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public BigDecimal sumByType(Connection connection, PassTransactionType type) {
        BigDecimal total = queryOne(connection,
                "SELECT COALESCE(SUM(amount), 0) FROM pass_transactions WHERE tx_type = ?",
                rs -> rs.getBigDecimal(1), type.name());
        return total == null ? BigDecimal.ZERO : total;
    }

    public long insert(Connection connection, long passId, PassTransactionType type,
                       BigDecimal amount, BigDecimal balanceAfter) {
        return insert(connection,
                "INSERT INTO pass_transactions (pass_id, tx_type, amount, balance_after, created_at) "
                        + "VALUES (?, ?, ?, ?, ?)",
                passId, type.name(), amount, balanceAfter, LocalDateTime.now());
    }

    private PassTransaction mapRow(ResultSet rs) throws SQLException {
        return new PassTransaction(
                id(rs.getLong("id")),
                id(rs.getLong("pass_id")),
                PassTransactionType.valueOf(rs.getString("tx_type")),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("balance_after"),
                rs.getTimestamp("created_at").toLocalDateTime());
    }
}

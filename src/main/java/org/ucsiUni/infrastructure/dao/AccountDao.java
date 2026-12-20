package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.Account;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

/** Access to the accounts table. Password hashes never leave this class except to the auth service. */
public class AccountDao extends DaoBase {

    public AccountDao(Database database) {
        super(database);
    }

    public record AccountRow(Account account, String passwordHash) {
    }

    public AccountRow findByEmail(String email) {
        try (Connection connection = database.getConnection()) {
            return findByEmail(connection, email);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public AccountRow findByEmail(Connection connection, String email) {
        return queryOne(connection,
                "SELECT id, email, password_hash, role, created_at FROM accounts WHERE email = ?",
                rs -> mapRow(rs), email);
    }

    public AccountRow findById(Connection connection, long id) {
        return queryOne(connection,
                "SELECT id, email, password_hash, role, created_at FROM accounts WHERE id = ?",
                rs -> mapRow(rs), id);
    }

    public long insert(Connection connection, String email, String passwordHash, Role role) {
        return insert(connection,
                "INSERT INTO accounts (email, password_hash, role, created_at) VALUES (?, ?, ?, ?)",
                email, passwordHash, role.name(), LocalDateTime.now());
    }

    public void updatePasswordHash(Connection connection, long accountId, String passwordHash) {
        update(connection, "UPDATE accounts SET password_hash = ? WHERE id = ?", passwordHash, accountId);
    }

    public void delete(Connection connection, long accountId) {
        update(connection, "DELETE FROM accounts WHERE id = ?", accountId);
    }

    public boolean isEmpty(Connection connection) {
        Integer count = queryOne(connection, "SELECT COUNT(*) FROM accounts", rs -> rs.getInt(1));
        return count == null || count == 0;
    }

    public long count(Connection connection) {
        Integer count = queryOne(connection, "SELECT COUNT(*) FROM accounts", rs -> rs.getInt(1));
        return count == null ? 0L : count;
    }

    private AccountRow mapRow(ResultSet rs) throws SQLException {
        Account account = new Account(id(rs.getLong("id")), rs.getString("email"),
                Role.valueOf(rs.getString("role")));
        return new AccountRow(account, rs.getString("password_hash"));
    }
}

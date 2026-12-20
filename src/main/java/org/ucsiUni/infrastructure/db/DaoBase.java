package org.ucsiUni.infrastructure.db;

import org.ucsiUni.shared.AppException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shared DAO helpers. Models use String ids while the database uses BIGINT
 * AUTO_INCREMENT, so every id crosses this class in exactly one place.
 */
public abstract class DaoBase {

    protected static final Logger LOG = Logger.getLogger(DaoBase.class.getName());

    protected final Database database;

    protected DaoBase(Database database) {
        this.database = database;
    }

    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    protected <T> List<T> query(Connection connection, String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rs.next()) {
                    results.add(mapper.map(rs));
                }
                return results;
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    protected <T> T queryOne(Connection connection, String sql, RowMapper<T> mapper, Object... params) {
        List<T> results = query(connection, sql, mapper, params);
        return results.isEmpty() ? null : results.get(0);
    }

    protected int update(Connection connection, String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /** Inserts one row and returns its generated BIGINT id. */
    protected long insert(Connection connection, String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new AppException("The database did not return a new id for the inserted row.");
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    protected void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            if (value == null) {
                ps.setObject(i + 1, null);
            } else if (value instanceof Long id) {
                ps.setLong(i + 1, id);
            } else if (value instanceof Integer number) {
                ps.setInt(i + 1, number);
            } else if (value instanceof Boolean flag) {
                ps.setBoolean(i + 1, flag);
            } else if (value instanceof java.math.BigDecimal decimal) {
                ps.setBigDecimal(i + 1, decimal);
            } else if (value instanceof java.time.LocalDate date) {
                ps.setDate(i + 1, java.sql.Date.valueOf(date));
            } else if (value instanceof java.time.LocalDateTime dateTime) {
                ps.setTimestamp(i + 1, java.sql.Timestamp.valueOf(dateTime));
            } else if (value instanceof java.time.LocalTime time) {
                ps.setTime(i + 1, java.sql.Time.valueOf(time));
            } else {
                ps.setString(i + 1, String.valueOf(value));
            }
        }
    }

    /** Translates JDBC failures into human-readable AppExceptions without leaking secrets. */
    protected AppException translate(SQLException e) {
        LOG.log(Level.WARNING, "Database operation failed", e);
        String message = e.getMessage() == null ? "" : e.getMessage();
        int code = e.getErrorCode();
        if (code == 1062 || message.contains("Duplicate entry")) {
            return new AppException("That record already exists. Check for duplicates and try again.", e);
        }
        if (code == 1451 || code == 1452 || message.contains("a foreign key constraint fails")) {
            return new AppException("This record is still linked to other records "
                    + "and cannot be changed here.", e);
        }
        if (code >= 3819 && code <= 3822 || message.contains("violated")) {
            return new AppException("The data does not satisfy a database rule. "
                    + "Check the values and try again.", e);
        }
        return new AppException("A database error occurred. Please try again.", e);
    }

    public static String id(long value) {
        return String.valueOf(value);
    }

    /** Parses a model String id at the DAO edge; bad ids become human-readable errors. */
    public static long parseId(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new AppException(label + " is missing.");
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            throw new AppException(label + " '" + value + "' is not valid.", e);
        }
    }

    public static Long parseIdOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseId(value, "Id");
    }
}

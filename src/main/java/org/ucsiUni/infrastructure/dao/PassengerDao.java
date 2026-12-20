package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.StudentPassenger;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Access to passengers (email comes from a JOIN with accounts).
 * Student discount is application-layer knowledge (STUDENT_DISCOUNT_RATE), granted only once the
 * student verification request is APPROVED by an admin.
 */
public class PassengerDao extends DaoBase {

    /** Single source of truth for the student discount (0.20 matches ModelTest). */
    public static final BigDecimal STUDENT_DISCOUNT_RATE = new BigDecimal("0.20");

    private static final String SELECT_PASSENGER =
            "SELECT p.id, p.account_id, p.passenger_type, p.full_name, p.phone, "
                    + "p.student_id, p.university, a.email, "
                    + "(SELECT r.status FROM student_requests r WHERE r.student_id = p.student_id "
                    + "ORDER BY r.id DESC LIMIT 1) AS verification "
                    + "FROM passengers p JOIN accounts a ON a.id = p.account_id";

    public PassengerDao(Database database) {
        super(database);
    }

    public List<Passenger> findAll() {
        try (Connection connection = database.getConnection()) {
            return findAll(connection);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<Passenger> findAll(Connection connection) {
        return query(connection, SELECT_PASSENGER + " ORDER BY p.full_name",
                rs -> mapPassengerWithoutPass(rs));
    }

    public Passenger findByAccountId(long accountId) {
        try (Connection connection = database.getConnection()) {
            return findByAccountId(connection, accountId);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public Passenger findByAccountId(Connection connection, long accountId) {
        return queryOne(connection, SELECT_PASSENGER + " WHERE p.account_id = ?",
                rs -> mapPassengerWithoutPass(rs), accountId);
    }

    public Passenger findById(Connection connection, long passengerId) {
        return queryOne(connection, SELECT_PASSENGER + " WHERE p.id = ?",
                rs -> mapPassengerWithoutPass(rs), passengerId);
    }

    public long insert(Connection connection, long accountId, boolean student, String fullName,
                       String phone, String studentId, String university) {
        return insert(connection,
                "INSERT INTO passengers (account_id, passenger_type, full_name, phone, "
                        + "student_id, university, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                accountId, student ? "STUDENT" : "REGULAR", fullName, phone,
                student ? studentId : null, student ? university : null, LocalDateTime.now());
    }

    public void updateProfile(Connection connection, long passengerId, String fullName, String phone) {
        update(connection, "UPDATE passengers SET full_name = ?, phone = ? WHERE id = ?",
                fullName, phone, passengerId);
    }

    /** Student ids are generated: STU00012 for passenger 12. */
    public void assignStudentId(Connection connection, long passengerId) {
        update(connection, "UPDATE passengers SET student_id = CONCAT('STU', LPAD(id, 5, '0')) WHERE id = ?", passengerId);
    }

    public Long accountIdOf(Connection connection, long passengerId) {
        return queryOne(connection, "SELECT account_id FROM passengers WHERE id = ?", rs -> rs.getLong(1), passengerId);
    }

    public void delete(Connection connection, long passengerId) {
        update(connection, "DELETE FROM passengers WHERE id = ?", passengerId);
    }

    public long count(Connection connection) {
        Integer count = queryOne(connection, "SELECT COUNT(*) FROM passengers", rs -> rs.getInt(1));
        return count == null ? 0L : count;
    }

    /** Builds the right model type: StudentPassenger for STUDENT rows, plain Passenger otherwise. */
    public Passenger mapPassengerWithoutPass(ResultSet rs) throws SQLException {
        String type = rs.getString("passenger_type");
        String passengerId = id(rs.getLong("id"));
        String name = rs.getString("full_name");
        String email = rs.getString("email");
        String phone = rs.getString("phone");
        if ("STUDENT".equals(type)) {
            return new StudentPassenger(passengerId, name, email, phone, null,
                    rs.getString("student_id"), rs.getString("university"),
                    "APPROVED".equals(rs.getString("verification")) ? STUDENT_DISCOUNT_RATE : BigDecimal.ZERO);
        }
        return new Passenger(passengerId, name, email, phone);
    }

    /**
     * Attaches a pass to a freshly mapped passenger. StudentPassenger stores
     * the travelPass ctor arg via setTravelPass; this remains for attach-after-map.
     */
    public void attachPass(Passenger passenger, TravelPass pass) {
        passenger.setTravelPass(pass);
    }
}

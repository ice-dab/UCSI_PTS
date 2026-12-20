package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Access to trip_records. Rows are mapped with full Passenger (incl. pass),
 * Route, Vehicle and Schedule objects.
 */
public class TripRecordDao extends DaoBase {

    private final PassengerDao passengerDao;
    private final RouteDao routeDao;
    private final VehicleDao vehicleDao;
    private final ScheduleDao scheduleDao;
    private final TravelPassDao travelPassDao;

    public TripRecordDao(Database database) {
        this(database, new PassengerDao(database), new RouteDao(database),
                new VehicleDao(database), new ScheduleDao(database), new TravelPassDao(database));
    }

    public TripRecordDao(Database database, PassengerDao passengerDao, RouteDao routeDao,
                         VehicleDao vehicleDao, ScheduleDao scheduleDao, TravelPassDao travelPassDao) {
        super(database);
        this.passengerDao = passengerDao;
        this.routeDao = routeDao;
        this.vehicleDao = vehicleDao;
        this.scheduleDao = scheduleDao;
        this.travelPassDao = travelPassDao;
    }

    public List<TripRecord> findByPassengerId(long passengerId) {
        try (Connection connection = database.getConnection()) {
            return findByPassengerId(connection, passengerId);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<TripRecord> findByPassengerId(Connection connection, long passengerId) {
        return query(connection,
                "SELECT id, passenger_id, pass_id, route_id, vehicle_id, schedule_id, fare, "
                        + "boarded_at, voided "
                        + "FROM trip_records WHERE passenger_id = ? ORDER BY boarded_at DESC, id DESC",
                rs -> mapRow(connection, rs), passengerId);
    }

    public List<TripRecord> findAll() {
        try (Connection connection = database.getConnection()) {
            return findAll(connection);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<TripRecord> findAll(Connection connection) {
        return query(connection,
                "SELECT id, passenger_id, pass_id, route_id, vehicle_id, schedule_id, fare, "
                        + "boarded_at, voided "
                        + "FROM trip_records ORDER BY boarded_at DESC, id DESC",
                rs -> mapRow(connection, rs));
    }

    public TripRecord findById(Connection connection, long tripId) {
        return queryOne(connection,
                "SELECT id, passenger_id, pass_id, route_id, vehicle_id, schedule_id, fare, "
                        + "boarded_at, voided "
                        + "FROM trip_records WHERE id = ?",
                rs -> mapRow(connection, rs), tripId);
    }

    public long insert(Connection connection, long passengerId, long passId, long routeId,
                       long vehicleId, Long scheduleId, BigDecimal fare, LocalDateTime boardedAt) {
        return insert(connection,
                "INSERT INTO trip_records (passenger_id, pass_id, route_id, vehicle_id, "
                        + "schedule_id, fare, boarded_at, voided, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                passengerId, passId, routeId, vehicleId, scheduleId, fare, boardedAt, false,
                LocalDateTime.now());
    }

    public void markVoided(Connection connection, long tripId) {
        update(connection, "UPDATE trip_records SET voided = 1 WHERE id = ?", tripId);
    }

    /** Non-voided trips for one vehicle + schedule on one calendar date (capacity check for recordTrip). */
    public long countTrips(Connection connection, long vehicleId, Long scheduleId, LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        Long count;
        if (scheduleId == null) {
            count = queryOne(connection,
                    "SELECT COUNT(*) FROM trip_records WHERE vehicle_id = ? AND schedule_id IS NULL "
                            + "AND COALESCE(voided, 0) = 0 AND boarded_at >= ? AND boarded_at < ?",
                    rs -> rs.getLong(1), vehicleId, start, end);
        } else {
            count = queryOne(connection,
                    "SELECT COUNT(*) FROM trip_records WHERE vehicle_id = ? AND schedule_id = ? "
                            + "AND COALESCE(voided, 0) = 0 AND boarded_at >= ? AND boarded_at < ?",
                    rs -> rs.getLong(1), vehicleId, scheduleId, start, end);
        }
        return count == null ? 0L : count;
    }

    public long countToday(Connection connection) {
        LocalDate today = LocalDate.now();
        Long count = queryOne(connection,
                "SELECT COUNT(*) FROM trip_records WHERE COALESCE(voided, 0) = 0 "
                        + "AND boarded_at >= ? AND boarded_at < ?",
                rs -> rs.getLong(1), today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        return count == null ? 0L : count;
    }

    public long count(Connection connection) {
        Long count = queryOne(connection, "SELECT COUNT(*) FROM trip_records", rs -> rs.getLong(1));
        return count == null ? 0L : count;
    }

    public TripRecord mapRow(Connection connection, ResultSet rs) throws SQLException {
        long passengerId = rs.getLong("passenger_id");
        long routeId = rs.getLong("route_id");
        long vehicleId = rs.getLong("vehicle_id");
        Long scheduleId = rs.getObject("schedule_id", Long.class);
        Passenger passenger = passengerDao.findById(connection, passengerId);
        if (passenger != null) {
            passengerDao.attachPass(passenger, travelPassDao.findByPassengerId(connection, passengerId));
        }
        Route route = routeDao.findById(connection, routeId);
        TransportVehicle vehicle = vehicleDao.findById(connection, vehicleId);
        Schedule schedule = scheduleId == null ? null : scheduleDao.findById(connection, scheduleId);
        return new TripRecord(
                id(rs.getLong("id")),
                passenger,
                route,
                vehicle,
                schedule,
                rs.getTimestamp("boarded_at").toLocalDateTime(),
                rs.getBigDecimal("fare"),
                rs.getBoolean("voided"));
    }
}

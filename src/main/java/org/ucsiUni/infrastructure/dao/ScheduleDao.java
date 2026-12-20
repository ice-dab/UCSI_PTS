package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;

/** Access to schedules. Each row is mapped with its full Route and TransportVehicle. */
public class ScheduleDao extends DaoBase {

    private final RouteDao routeDao;
    private final VehicleDao vehicleDao;

    public ScheduleDao(Database database) {
        this(database, new RouteDao(database), new VehicleDao(database));
    }

    public ScheduleDao(Database database, RouteDao routeDao, VehicleDao vehicleDao) {
        super(database);
        this.routeDao = routeDao;
        this.vehicleDao = vehicleDao;
    }

    public List<Schedule> findAll() {
        try (Connection connection = database.getConnection()) {
            return findAll(connection);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<Schedule> findAll(Connection connection) {
        return query(connection,
                "SELECT id, route_id, vehicle_id, departure_time, day_type FROM schedules "
                        + "ORDER BY departure_time",
                rs -> mapRow(connection, rs));
    }

    public List<Schedule> findByRouteId(Connection connection, long routeId) {
        return query(connection,
                "SELECT id, route_id, vehicle_id, departure_time, day_type FROM schedules "
                        + "WHERE route_id = ? ORDER BY departure_time",
                rs -> mapRow(connection, rs), routeId);
    }

    public Schedule findById(Connection connection, long scheduleId) {
        return queryOne(connection,
                "SELECT id, route_id, vehicle_id, departure_time, day_type FROM schedules WHERE id = ?",
                rs -> mapRow(connection, rs), scheduleId);
    }

    public long insert(Connection connection, long routeId, long vehicleId, LocalTime departureTime,
                       DayType dayType) {
        return insert(connection,
                "INSERT INTO schedules (route_id, vehicle_id, departure_time, day_type) "
                        + "VALUES (?, ?, ?, ?)",
                routeId, vehicleId, departureTime, dayType.name());
    }

    public void update(Connection connection, long scheduleId, long routeId, long vehicleId,
                       LocalTime departureTime, DayType dayType) {
        update(connection,
                "UPDATE schedules SET route_id = ?, vehicle_id = ?, departure_time = ?, "
                        + "day_type = ? WHERE id = ?",
                routeId, vehicleId, departureTime, dayType.name(), scheduleId);
    }

    public void delete(Connection connection, long scheduleId) {
        update(connection, "DELETE FROM schedules WHERE id = ?", scheduleId);
    }

    public long count(Connection connection) {
        Long count = queryOne(connection, "SELECT COUNT(*) FROM schedules", rs -> rs.getLong(1));
        return count == null ? 0L : count;
    }

    public Schedule mapRow(Connection connection, ResultSet rs) throws SQLException {
        long routeId = rs.getLong("route_id");
        long vehicleId = rs.getLong("vehicle_id");
        Route route = routeDao.findById(connection, routeId);
        TransportVehicle vehicle = vehicleDao.findById(connection, vehicleId);
        if (route == null || vehicle == null) {
            throw translate(new SQLException("Schedule references a missing route or vehicle"));
        }
        return new Schedule(id(rs.getLong("id")), route, vehicle,
                rs.getTime("departure_time").toLocalTime(),
                DayType.valueOf(rs.getString("day_type")));
    }
}

package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Access to routes and their stops. RouteStop has no id in the model, so only
 * name/sequence/offset are mapped.
 */
public class RouteDao extends DaoBase {

    public RouteDao(Database database) {
        super(database);
    }

    private record RouteFields(String id, String name, String start, String end,
                               BigDecimal distanceKm, BigDecimal baseFare) {
    }

    public List<Route> findAll() {
        try (Connection connection = database.getConnection()) {
            return findAll(connection);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<Route> findAll(Connection connection) {
        List<RouteFields> fields = query(connection,
                "SELECT id, route_name, start_point, end_point, distance_km, base_fare "
                        + "FROM routes ORDER BY route_name",
                rs -> mapFields(rs));
        List<Route> routes = new ArrayList<>();
        for (RouteFields field : fields) {
            routes.add(toRoute(connection, field));
        }
        return routes;
    }

    public Route findById(long routeId) {
        try (Connection connection = database.getConnection()) {
            return findById(connection, routeId);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public Route findById(Connection connection, long routeId) {
        RouteFields fields = queryOne(connection,
                "SELECT id, route_name, start_point, end_point, distance_km, base_fare "
                        + "FROM routes WHERE id = ?",
                rs -> mapFields(rs), routeId);
        return fields == null ? null : toRoute(connection, fields);
    }

    public List<Route> search(Connection connection, String fromText, String toText) {
        String from = fromText == null ? "" : fromText.trim().toLowerCase();
        String to = toText == null ? "" : toText.trim().toLowerCase();
        List<Route> matched = new ArrayList<>();
        for (Route route : findAll(connection)) {
            boolean fromOk = from.isBlank() || containsIgnoreCase(route.getStartPoint(), from)
                    || containsIgnoreCase(route.getEndPoint(), from) || stopNamesMatch(route, from);
            boolean toOk = to.isBlank() || containsIgnoreCase(route.getStartPoint(), to)
                    || containsIgnoreCase(route.getEndPoint(), to) || stopNamesMatch(route, to);
            if (fromOk && toOk) {
                matched.add(route);
            }
        }
        return matched;
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    private static boolean stopNamesMatch(Route route, String needle) {
        for (RouteStop stop : route.getStops()) {
            if (containsIgnoreCase(stop.getName(), needle)) {
                return true;
            }
        }
        return false;
    }

    public List<RouteStop> findStops(Connection connection, long routeId) {
        return query(connection,
                "SELECT stop_name, sequence_no, offset_minutes FROM route_stops "
                        + "WHERE route_id = ? ORDER BY sequence_no",
                rs -> new RouteStop(rs.getString("stop_name"), rs.getInt("sequence_no"),
                        rs.getInt("offset_minutes")),
                routeId);
    }

    public long insert(Connection connection, String routeName, String startPoint, String endPoint,
                       BigDecimal distanceKm, BigDecimal baseFare) {
        return insert(connection,
                "INSERT INTO routes (route_name, start_point, end_point, distance_km, base_fare) "
                        + "VALUES (?, ?, ?, ?, ?)",
                routeName, startPoint, endPoint, distanceKm, baseFare);
    }

    public void insertStop(Connection connection, long routeId, RouteStop stop) {
        insert(connection,
                "INSERT INTO route_stops (route_id, stop_name, sequence_no, offset_minutes) "
                        + "VALUES (?, ?, ?, ?)",
                routeId, stop.getName(), stop.getSequence(), stop.getOffsetMinutes());
    }

    public void update(Connection connection, long routeId, String routeName, String startPoint,
                       String endPoint, BigDecimal distanceKm, BigDecimal baseFare) {
        update(connection,
                "UPDATE routes SET route_name = ?, start_point = ?, end_point = ?, "
                        + "distance_km = ?, base_fare = ? WHERE id = ?",
                routeName, startPoint, endPoint, distanceKm, baseFare, routeId);
    }

    public void deleteStops(Connection connection, long routeId) {
        update(connection, "DELETE FROM route_stops WHERE route_id = ?", routeId);
    }

    public void delete(Connection connection, long routeId) {
        update(connection, "DELETE FROM routes WHERE id = ?", routeId);
    }

    public long count(Connection connection) {
        Integer count = queryOne(connection, "SELECT COUNT(*) FROM routes", rs -> rs.getInt(1));
        return count == null ? 0L : count;
    }

    private Route toRoute(Connection connection, RouteFields fields) {
        List<RouteStop> stops = findStops(connection, parseId(fields.id(), "Route id"));
        return new Route(fields.id(), fields.name(), fields.start(), fields.end(),
                stops, fields.distanceKm(), fields.baseFare());
    }

    private RouteFields mapFields(ResultSet rs) throws SQLException {
        return new RouteFields(
                id(rs.getLong("id")),
                rs.getString("route_name"),
                rs.getString("start_point"),
                rs.getString("end_point"),
                rs.getBigDecimal("distance_km"),
                rs.getBigDecimal("base_fare"));
    }
}

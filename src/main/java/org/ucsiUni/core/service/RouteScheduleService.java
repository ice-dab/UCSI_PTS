package org.ucsiUni.core.service;

import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.infrastructure.dao.RouteDao;
import org.ucsiUni.infrastructure.dao.ScheduleDao;
import org.ucsiUni.infrastructure.dao.VehicleDao;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;
import org.ucsiUni.shared.AppException;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;

/**
 * M2 Route/Schedule: catalog, search by origin/destination, route detail with
 * stops, schedules per route, ETA helpers.
 */
public class RouteScheduleService {

    private final Database database;
    private final RouteDao routeDao;
    private final ScheduleDao scheduleDao;
    private final VehicleDao vehicleDao;

    public RouteScheduleService(Database database) {
        this.database = database;
        this.routeDao = new RouteDao(database);
        this.scheduleDao = new ScheduleDao(database);
        this.vehicleDao = new VehicleDao(database);
    }

    public List<Route> listRoutes() {
        try (Connection connection = database.getConnection()) {
            return routeDao.findAll(connection);
        } catch (SQLException e) {
            throw new AppException("Cannot load routes. Please try again.", e);
        }
    }

    public List<Route> searchRoutes(String fromText, String toText) {
        try (Connection connection = database.getConnection()) {
            return routeDao.search(connection, fromText, toText);
        } catch (SQLException e) {
            throw new AppException("Route search failed. Please try again.", e);
        }
    }

    public Route getRoute(String routeId) {
        long id = DaoBase.parseId(routeId, "Route id");
        try (Connection connection = database.getConnection()) {
            Route route = routeDao.findById(connection, id);
            if (route == null) {
                throw new AppException("Route not found.");
            }
            return route;
        } catch (SQLException e) {
            throw new AppException("Cannot load the route. Please try again.", e);
        }
    }

    public List<RouteStop> getStops(String routeId) {
        return getRoute(routeId).getStops();
    }

    public List<Schedule> schedulesForRoute(String routeId) {
        long id = DaoBase.parseId(routeId, "Route id");
        try (Connection connection = database.getConnection()) {
            return scheduleDao.findByRouteId(connection, id);
        } catch (SQLException e) {
            throw new AppException("Cannot load schedules. Please try again.", e);
        }
    }

    public List<Schedule> schedulesForRouteOnDay(String routeId, DayType dayType) {
        return schedulesForRoute(routeId).stream()
                .filter(schedule -> dayType == null || schedule.getDayType() == dayType
                        || schedule.getDayType() == DayType.DAILY)
                .toList();
    }

    public LocalTime etaAt(Schedule schedule, RouteStop stop) {
        if (schedule == null || stop == null) {
            throw new AppException("Schedule and stop are required to compute ETA.");
        }
        return schedule.etaAt(stop);
    }

    public List<TransportVehicle> vehicles() {
        try (Connection connection = database.getConnection()) {
            return vehicleDao.findAll(connection);
        } catch (SQLException e) {
            throw new AppException("Cannot load vehicles. Please try again.", e);
        }
    }
}

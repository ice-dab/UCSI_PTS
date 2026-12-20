package org.ucsiUni.core.service;

import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.infrastructure.dao.AccountDao;
import org.ucsiUni.infrastructure.dao.PassTransactionDao;
import org.ucsiUni.infrastructure.dao.PassengerDao;
import org.ucsiUni.infrastructure.dao.RouteDao;
import org.ucsiUni.infrastructure.dao.ScheduleDao;
import org.ucsiUni.infrastructure.dao.TravelPassDao;
import org.ucsiUni.infrastructure.dao.TripRecordDao;
import org.ucsiUni.infrastructure.dao.VehicleDao;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;
import org.ucsiUni.security.Session;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.shared.ValidationException;
import org.ucsiUni.shared.Validator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * M4 Admin: dashboard aggregates, CRUD for routes/vehicles/schedules,
 * passenger management, all trips + void.
 */
public class AdminService {

    private final Database database;
    private final AccountDao accountDao;
    private final PassengerDao passengerDao;
    private final TravelPassDao travelPassDao;
    private final PassTransactionDao passTransactionDao;
    private final RouteDao routeDao;
    private final VehicleDao vehicleDao;
    private final ScheduleDao scheduleDao;
    private final TripRecordDao tripRecordDao;

    public AdminService(Database database) {
        this.database = database;
        this.accountDao = new AccountDao(database);
        this.passengerDao = new PassengerDao(database);
        this.travelPassDao = new TravelPassDao(database);
        this.passTransactionDao = new PassTransactionDao(database);
        this.routeDao = new RouteDao(database);
        this.vehicleDao = new VehicleDao(database);
        this.scheduleDao = new ScheduleDao(database);
        this.tripRecordDao = new TripRecordDao(database);
    }

    public DashboardStats dashboard(Session session) {
        session.requireAdmin();
        try (Connection connection = database.getConnection()) {
            long passengers = passengerDao.count(connection);
            long accounts = accountDao.count(connection);
            long tripsToday = tripRecordDao.countToday(connection);
            long totalTrips = tripRecordDao.count(connection);
            long routes = routeDao.count(connection);
            long vehicles = vehicleDao.count(connection);
            long schedules = scheduleDao.count(connection);
            BigDecimal fareRevenue = passTransactionDao.sumByType(connection, PassTransactionType.FARE);
            BigDecimal purchaseRevenue = passTransactionDao.sumByType(connection,
                    PassTransactionType.PURCHASE);
            Map<VehicleStatus, Long> byStatus = Map.of(
                    VehicleStatus.IN_SERVICE, vehicleDao.countByStatus(connection, VehicleStatus.IN_SERVICE),
                    VehicleStatus.IDLE, vehicleDao.countByStatus(connection, VehicleStatus.IDLE),
                    VehicleStatus.MAINTENANCE,
                    vehicleDao.countByStatus(connection, VehicleStatus.MAINTENANCE),
                    VehicleStatus.CHARGING, vehicleDao.countByStatus(connection, VehicleStatus.CHARGING));
            return new DashboardStats(passengers, accounts, tripsToday, totalTrips, routes, vehicles,
                    schedules, fareRevenue, purchaseRevenue, byStatus);
        } catch (SQLException e) {
            throw new AppException("Cannot load the dashboard. Please try again.", e);
        }
    }

    public record DashboardStats(long passengerCount, long accountCount, long tripsToday, long totalTrips,
                                 long routeCount, long vehicleCount, long scheduleCount,
                                 BigDecimal fareRevenue, BigDecimal purchaseRevenue,
                                 Map<VehicleStatus, Long> vehiclesByStatus) {
    }

    // ----- Routes -----

    /**
     * The stop order is the route: the first stop is the start terminal, the last one the end terminal and the
     * route is named "start - end". Reordering moves the names, the travel times stay with their positions
     * (they must keep growing along the route).
     */
    static List<RouteStop> orderedStops(List<RouteStop> stops) {
        if (stops == null || stops.size() < 2) {
            throw new ValidationException("A route needs at least two stops: its start and end terminal.");
        }
        List<Integer> offsets = stops.stream().map(RouteStop::getOffsetMinutes).sorted().toList();
        List<RouteStop> out = new java.util.ArrayList<>();
        for (int i = 0; i < stops.size(); i++) {
            String name = stops.get(i).getName() == null ? "" : stops.get(i).getName().trim();
            if (name.isEmpty()) {
                throw new ValidationException("Every stop needs a name.");
            }
            out.add(new RouteStop(name, i + 1, i == 0 ? 0 : offsets.get(i)));
        }
        return out;
    }

    static String terminalName(List<RouteStop> stops) {
        return stops.get(0).getName() + " - " + stops.get(stops.size() - 1).getName();
    }

    public List<Route> listRoutes(Session session) {
        session.requireAdmin();
        return routeDao.findAll();
    }

    public Route createRoute(Session session, String routeName, String startPoint, String endPoint,
                             BigDecimal distanceKm, BigDecimal baseFare, List<RouteStop> stops) {
        session.requireAdmin();
        stops = orderedStops(stops);
        routeName = terminalName(stops);
        startPoint = stops.get(0).getName();
        endPoint = stops.get(stops.size() - 1).getName();
        validateRoute(routeName, startPoint, endPoint, distanceKm, baseFare);
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long routeId = routeDao.insert(connection, routeName.trim(), startPoint.trim(),
                        endPoint.trim(), distanceKm, baseFare);
                if (stops != null) {
                    for (RouteStop stop : stops) {
                        routeDao.insertStop(connection, routeId, stop);
                    }
                }
                connection.commit();
                return routeDao.findById(connection, routeId);
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Route creation failed. Please try again.", e);
        }
    }

    public Route updateRoute(Session session, String routeId, String routeName, String startPoint,
                             String endPoint,
                             BigDecimal distanceKm, BigDecimal baseFare, List<RouteStop> stops) {
        session.requireAdmin();
        stops = orderedStops(stops);
        routeName = terminalName(stops);
        startPoint = stops.get(0).getName();
        endPoint = stops.get(stops.size() - 1).getName();
        validateRoute(routeName, startPoint, endPoint, distanceKm, baseFare);
        long id = DaoBase.parseId(routeId, "Route id");
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                routeDao.update(connection, id, routeName.trim(), startPoint.trim(), endPoint.trim(),
                        distanceKm, baseFare);
                routeDao.deleteStops(connection, id);
                if (stops != null) {
                    for (RouteStop stop : stops) {
                        routeDao.insertStop(connection, id, stop);
                    }
                }
                connection.commit();
                return routeDao.findById(connection, id);
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Route update failed. Please try again.", e);
        }
    }

    public void deleteRoute(Session session, String routeId) {
        session.requireAdmin();
        long id = DaoBase.parseId(routeId, "Route id");
        try (Connection connection = database.getConnection()) {
            routeDao.delete(connection, id);
        } catch (SQLException e) {
            throw new AppException("Route deletion failed. It may still be used by schedules or trips.", e);
        }
    }

    private void validateRoute(String routeName, String startPoint, String endPoint,
                               BigDecimal distanceKm, BigDecimal baseFare) {
        if (!Validator.nonBlank(routeName)) {
            throw new ValidationException("Route name must not be blank.");
        }
        if (!Validator.nonBlank(startPoint) || !Validator.nonBlank(endPoint)) {
            throw new ValidationException("Start and end points must not be blank.");
        }
        if (distanceKm == null || distanceKm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Distance must be greater than zero.");
        }
        if (baseFare == null || baseFare.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Base fare must be greater than zero.");
        }
    }

    // ----- Vehicles -----

    public List<TransportVehicle> listVehicles(Session session) {
        session.requireAdmin();
        return vehicleDao.findAll();
    }

    public TransportVehicle createVehicle(Session session, TransportVehicle vehicle) {
        session.requireAdmin();
        if (vehicle == null) {
            throw new ValidationException("Vehicle is required.");
        }
        try (Connection connection = database.getConnection()) {
            long id = vehicleDao.insert(connection, vehicle);
            return vehicleDao.findById(connection, id);
        } catch (SQLException e) {
            throw new AppException("Vehicle creation failed. Please try again.", e);
        }
    }

    public TransportVehicle updateVehicle(Session session, String vehicleId, String vehicleName, int capacity,
                                          VehicleStatus status, String lastLocation, String currentRouteId) {
        session.requireAdmin();
        if (!Validator.nonBlank(vehicleName)) {
            throw new ValidationException("Vehicle name must not be blank.");
        }
        if (capacity <= 0) {
            throw new ValidationException("Capacity must be greater than zero.");
        }
        if (status == null) {
            throw new ValidationException("Vehicle status is required.");
        }
        long id = DaoBase.parseId(vehicleId, "Vehicle id");
        try (Connection connection = database.getConnection()) {
            vehicleDao.update(connection, id, vehicleName.trim(), capacity, status,
                    lastLocation == null ? "" : lastLocation.trim(), currentRouteId);
            return vehicleDao.findById(connection, id);
        } catch (SQLException e) {
            throw new AppException("Vehicle update failed. Please try again.", e);
        }
    }

    public void deleteVehicle(Session session, String vehicleId) {
        session.requireAdmin();
        long id = DaoBase.parseId(vehicleId, "Vehicle id");
        try (Connection connection = database.getConnection()) {
            vehicleDao.delete(connection, id);
        } catch (SQLException e) {
            throw new AppException("Vehicle deletion failed. It may still be used by schedules or trips.", e);
        }
    }

    // ----- Schedules -----

    public List<Schedule> listSchedules(Session session) {
        session.requireAdmin();
        return scheduleDao.findAll();
    }

    public Schedule createSchedule(Session session, String routeId, String vehicleId,
                                   LocalTime departureTime, DayType dayType) {
        session.requireAdmin();
        if (departureTime == null || dayType == null) {
            throw new ValidationException("Departure time and day type are required.");
        }
        long route = DaoBase.parseId(routeId, "Route id");
        long vehicle = DaoBase.parseId(vehicleId, "Vehicle id");
        try (Connection connection = database.getConnection()) {
            long id = scheduleDao.insert(connection, route, vehicle, departureTime, dayType);
            return scheduleDao.findById(connection, id);
        } catch (SQLException e) {
            throw new AppException("Schedule creation failed. Please try again.", e);
        }
    }

    public Schedule updateSchedule(Session session, String scheduleId, String routeId, String vehicleId,
                                   LocalTime departureTime, DayType dayType) {
        session.requireAdmin();
        if (departureTime == null || dayType == null) {
            throw new ValidationException("Departure time and day type are required.");
        }
        long id = DaoBase.parseId(scheduleId, "Schedule id");
        long route = DaoBase.parseId(routeId, "Route id");
        long vehicle = DaoBase.parseId(vehicleId, "Vehicle id");
        try (Connection connection = database.getConnection()) {
            scheduleDao.update(connection, id, route, vehicle, departureTime, dayType);
            return scheduleDao.findById(connection, id);
        } catch (SQLException e) {
            throw new AppException("Schedule update failed. Please try again.", e);
        }
    }

    public void deleteSchedule(Session session, String scheduleId) {
        session.requireAdmin();
        long id = DaoBase.parseId(scheduleId, "Schedule id");
        try (Connection connection = database.getConnection()) {
            scheduleDao.delete(connection, id);
        } catch (SQLException e) {
            throw new AppException("Schedule deletion failed. It may still be used by trips.", e);
        }
    }

    // ----- Passengers -----

    public List<Passenger> listPassengers(Session session) {
        session.requireAdmin();
        // Note: one pass lookup per passenger (N+1); a joined query if the list grows past a few hundred.
        try (Connection connection = database.getConnection()) {
            List<Passenger> passengers = passengerDao.findAll(connection);
            for (Passenger passenger : passengers) {
                long id = DaoBase.parseId(passenger.getPassengerId(), "Passenger id");
                passengerDao.attachPass(passenger, travelPassDao.findByPassengerId(connection, id));
            }
            return passengers;
        } catch (SQLException e) {
            throw new AppException("Cannot load passengers. Please try again.", e);
        }
    }

    public Passenger getPassenger(Session session, String passengerId) {
        session.requireAdmin();
        long id = DaoBase.parseId(passengerId, "Passenger id");
        try (Connection connection = database.getConnection()) {
            Passenger passenger = passengerDao.findById(connection, id);
            if (passenger != null) {
                passengerDao.attachPass(passenger, travelPassDao.findByPassengerId(connection, id));
            }
            return passenger;
        } catch (SQLException e) {
            throw new AppException("Cannot load the passenger. Please try again.", e);
        }
    }

    public Passenger updatePassenger(Session session, String passengerId, String fullName, String phone) {
        session.requireAdmin();
        if (!Validator.nonBlank(fullName)) {
            throw new ValidationException("Full name must not be blank.");
        }
        if (phone != null && !phone.isBlank() && !Validator.isValidPhone(phone.trim())) {
            throw new ValidationException("Phone number format is not valid.");
        }
        long id = DaoBase.parseId(passengerId, "Passenger id");
        try (Connection connection = database.getConnection()) {
            passengerDao.updateProfile(connection, id, fullName.trim(), phone == null ? null : phone.trim());
            Passenger passenger = passengerDao.findById(connection, id);
            passengerDao.attachPass(passenger, travelPassDao.findByPassengerId(connection, id));
            return passenger;
        } catch (SQLException e) {
            throw new AppException("Passenger update failed. Please try again.", e);
        }
    }

    public void deletePassenger(Session session, String passengerId) {
        session.requireAdmin();
        long id = DaoBase.parseId(passengerId, "Passenger id");
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Long accountId = passengerDao.accountIdOf(connection, id);
                passengerDao.delete(connection, id);
                if (accountId != null) {
                    accountDao.delete(connection, accountId); // frees the email so it can register again
                }
                connection.commit();
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            // FK RESTRICT turns history-linked deletes into a clean message, never a crash.
            throw new AppException("This passenger cannot be deleted because they have travel history. "
                    + "Void related trips first or keep the account.", e);
        }
    }

    // ----- Trips -----

    public List<TripRecord> listAllTrips(Session session) {
        session.requireAdmin();
        return tripRecordDao.findAll();
    }
}

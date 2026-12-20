package org.ucsiUni.core.service;

import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.core.model.TripRecord;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * M3 Trip: recordTrip is the only balance-deduction path and runs as ONE JDBC transaction:
 * SELECT ... FOR UPDATE on travel_passes, expiry + balance + capacity checks,
 * balance deduct, INSERT trip + FARE transaction. voidTrip refunds in one transaction.
 */
public class TripService {

    private final Database database;
    private final PassengerDao passengerDao;
    private final TravelPassDao travelPassDao;
    private final PassTransactionDao passTransactionDao;
    private final RouteDao routeDao;
    private final ScheduleDao scheduleDao;
    private final VehicleDao vehicleDao;
    private final TripRecordDao tripRecordDao;

    public TripService(Database database) {
        this.database = database;
        this.passengerDao = new PassengerDao(database);
        this.travelPassDao = new TravelPassDao(database);
        this.passTransactionDao = new PassTransactionDao(database);
        this.routeDao = new RouteDao(database);
        this.scheduleDao = new ScheduleDao(database);
        this.vehicleDao = new VehicleDao(database);
        this.tripRecordDao = new TripRecordDao(database);
    }

    public TripRecord recordTrip(Session session, String routeId, String scheduleId, String vehicleId,
                                 LocalDateTime boardedAt) {
        Passenger passenger = session.requirePassenger();
        long passengerId = DaoBase.parseId(passenger.getPassengerId(), "Passenger id");
        long routeIdValue = DaoBase.parseId(routeId, "Route id");
        long vehicleIdValue = DaoBase.parseId(vehicleId, "Vehicle id");
        Long scheduleIdValue = scheduleId == null || scheduleId.isBlank()
                ? null : DaoBase.parseId(scheduleId, "Schedule id");
        LocalDateTime when = boardedAt == null ? LocalDateTime.now() : boardedAt;

        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                TravelPass locked = selectPassForUpdate(connection, passengerId);
                if (locked == null) {
                    throw new AppException("You do not have a travel pass yet. Buy a pass first.");
                }
                if (locked.getExpiryDate().isBefore(when.toLocalDate())) {
                    throw new AppException("Your travel pass has expired. Renew it before traveling.");
                }
                Route route = routeDao.findById(connection, routeIdValue);
                if (route == null) {
                    throw new AppException("Route not found.");
                }
                TransportVehicle vehicle = vehicleDao.findById(connection, vehicleIdValue);
                if (vehicle == null) {
                    throw new AppException("Vehicle not found.");
                }
                Schedule schedule = null;
                if (scheduleIdValue != null) {
                    schedule = scheduleDao.findById(connection, scheduleIdValue);
                    if (schedule == null) {
                        throw new AppException("Schedule not found.");
                    }
                }
                BigDecimal fare = calculateFare(route, passenger);
                if (locked.getBalance().compareTo(fare) < 0) {
                    throw new AppException("Insufficient pass balance for this fare (" + fare
                            + "). Top up first.");
                }
                long taken = tripRecordDao.countTrips(connection, vehicleIdValue, scheduleIdValue,
                        when.toLocalDate());
                if (taken >= vehicle.getCapacity()) {
                    throw new AppException("This vehicle is already full for that schedule and date.");
                }
                BigDecimal newBalance = locked.getBalance().subtract(fare).setScale(2, RoundingMode.HALF_UP);
                long passId = DaoBase.parseId(locked.getPassId(), "Pass id");
                travelPassDao.updateBalance(connection, passId, newBalance);
                long tripId = tripRecordDao.insert(connection, passengerId, passId, routeIdValue,
                        vehicleIdValue, scheduleIdValue, fare, when);
                passTransactionDao.insert(connection, passId, PassTransactionType.FARE, fare, newBalance);
                connection.commit();
                TravelPass updated = travelPassDao.findByPassengerId(connection, passengerId);
                passenger.setTravelPass(updated);
                return tripRecordDao.findById(connection, tripId);
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Trip recording failed. Please try again.", e);
        }
    }

    public TripRecord voidTrip(Session session, String tripId) {
        session.requireAdmin();
        long id = DaoBase.parseId(tripId, "Trip id");
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                TripRecord trip = tripRecordDao.findById(connection, id);
                if (trip == null) {
                    throw new AppException("Trip not found.");
                }
                if (trip.isVoided()) {
                    throw new AppException("This trip has already been voided.");
                }
                long passengerId = DaoBase.parseId(trip.getPassenger().getPassengerId(), "Passenger id");
                TravelPass locked = selectPassForUpdate(connection, passengerId);
                if (locked == null) {
                    throw new AppException("Travel pass not found for this trip.");
                }
                long passId = DaoBase.parseId(locked.getPassId(), "Pass id");
                BigDecimal newBalance = locked.getBalance().add(trip.getFare())
                        .setScale(2, RoundingMode.HALF_UP);
                tripRecordDao.markVoided(connection, id);
                travelPassDao.updateBalance(connection, passId, newBalance);
                passTransactionDao.insert(connection, passId, PassTransactionType.REFUND,
                        trip.getFare(), newBalance);
                connection.commit();
                return tripRecordDao.findById(connection, id);
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Voiding the trip failed. Please try again.", e);
        }
    }

    public List<TripRecord> myTrips(Session session) {
        Passenger passenger = session.requirePassenger();
        long passengerId = DaoBase.parseId(passenger.getPassengerId(), "Passenger id");
        return tripRecordDao.findByPassengerId(passengerId);
    }

    public List<TripRecord> myTrips(Session session, LocalDate from, LocalDate to) {
        List<TripRecord> trips = myTrips(session);
        if (from == null && to == null) {
            return trips;
        }
        return trips.stream()
                .filter(trip -> from == null || !trip.getBoardedAt().toLocalDate().isBefore(from))
                .filter(trip -> to == null || !trip.getBoardedAt().toLocalDate().isAfter(to))
                .toList();
    }

    public BigDecimal calculateFare(Route route, Passenger passenger) {
        return TripRecord.fareFor(route.getBaseFare(), passenger);
    }

    /** Locks the pass row so concurrent trips cannot double-spend the same balance. */
    private TravelPass selectPassForUpdate(Connection connection, long passengerId) {
        String sql = "SELECT id, passenger_id, pass_type, balance, expiry_date FROM travel_passes "
                + "WHERE passenger_id = ? FOR UPDATE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, passengerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return travelPassDao.mapRow(rs);
            }
        } catch (SQLException e) {
            throw new AppException("Cannot lock the travel pass. Please try again.", e);
        }
    }
}

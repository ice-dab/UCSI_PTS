package org.ucsiUni.core.service;

import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.infrastructure.dao.AccountDao;
import org.ucsiUni.infrastructure.dao.FeedsDao;
import org.ucsiUni.infrastructure.dao.PassTransactionDao;
import org.ucsiUni.infrastructure.dao.PassengerDao;
import org.ucsiUni.infrastructure.dao.RouteDao;
import org.ucsiUni.infrastructure.dao.ScheduleDao;
import org.ucsiUni.infrastructure.dao.TravelPassDao;
import org.ucsiUni.infrastructure.dao.TripRecordDao;
import org.ucsiUni.infrastructure.dao.VehicleDao;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.shared.AppException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Seeds demo data only when accounts is empty (idempotent).
 * Note: demo credentials; production: delete DemoData.
 * Demo passwords are documented in README.md for local review only.
 * Schedules below are illustrative, not a real operator timetable.
 */
public class DemoData {

    public static final String ADMIN_EMAIL = "admin"; // login name
    public static final String ADMIN_PASSWORD = "Admin1234";
    public static final String REGULAR_EMAIL = "passenger1@pts.local";
    public static final String REGULAR_PASSWORD = "Passenger1234";
    public static final String STUDENT_EMAIL = "student1@pts.local";
    public static final String STUDENT_PASSWORD = "Student1234";

    private final Database database;
    private final PasswordHasher passwordHasher;
    private final AccountDao accountDao;
    private final PassengerDao passengerDao;
    private final TravelPassDao travelPassDao;
    private final PassTransactionDao passTransactionDao;
    private final RouteDao routeDao;
    private final VehicleDao vehicleDao;
    private final ScheduleDao scheduleDao;
    private final TripRecordDao tripRecordDao;
    private final FeedsDao feedsDao;

    public DemoData(Database database, PasswordHasher passwordHasher) {
        this.database = database;
        this.passwordHasher = passwordHasher;
        this.accountDao = new AccountDao(database);
        this.passengerDao = new PassengerDao(database);
        this.travelPassDao = new TravelPassDao(database);
        this.passTransactionDao = new PassTransactionDao(database);
        this.routeDao = new RouteDao(database);
        this.vehicleDao = new VehicleDao(database);
        this.scheduleDao = new ScheduleDao(database);
        this.tripRecordDao = new TripRecordDao(database);
        this.feedsDao = new FeedsDao(database);
    }

    public boolean seedIfEmpty() {
        try (Connection connection = database.getConnection()) {
            if (!accountDao.isEmpty(connection)) {
                return false;
            }
            connection.setAutoCommit(false);
            try {
                seed(connection);
                connection.commit();
                return true;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Demo data seeding failed.", e);
        }
    }

    /**
     * Base data only: the admin account plus the operating network (routes, stops, fleet, timetable, notices).
     * Passengers, students, trips and approval requests are never pre-loaded: they are created in the app.
     */
    private void seed(Connection connection) {
        seedBase(connection);
    }

    private List<List<Long>> seedBase(Connection connection) {
        // Admin (no passenger row).
        accountDao.insert(connection, ADMIN_EMAIL, passwordHasher.hash(ADMIN_PASSWORD), Role.ADMIN);

        List<Long> routeIds = seedRoutes(connection);
        List<Long> vehicleIds = seedVehicles(connection, routeIds);
        seedSchedules(connection, routeIds, vehicleIds);
        seedFeeds(connection);
        return List.of(routeIds, vehicleIds);
    }

    /** Integration tests only (pts_test): the old fixture with sample passengers and trips. */
    public boolean seedWithSamplePeopleIfEmpty() {
        try (Connection connection = database.getConnection()) {
            if (!accountDao.isEmpty(connection)) {
                return false;
            }
            connection.setAutoCommit(false);
            try {
                List<List<Long>> base = seedBase(connection);
                seedSamplePeople(connection, base.get(0), base.get(1));
                connection.commit();
                return true;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Test data seeding failed.", e);
        }
    }

    private void seedSamplePeople(Connection connection, List<Long> routeIds, List<Long> vehicleIds) {
        List<Long> passengerIds = new ArrayList<>();
        List<Boolean> passengerStudents = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            boolean student = i <= 3;
            String email = student ? "student" + i + "@pts.local" : "passenger" + (i - 3) + "@pts.local";
            String password = student ? STUDENT_PASSWORD : REGULAR_PASSWORD;
            String name = student ? "Demo Student " + i : "Demo Passenger " + (i - 3);
            long accountId = accountDao.insert(connection, email,
                    passwordHasher.hash(password), Role.PASSENGER);
            long passengerId = passengerDao.insert(connection, accountId, student, name,
                    "01234567" + String.format("%02d", i),
                    student ? "STU2026-" + i : null,
                    student ? "UCSI University" : null);
            passengerIds.add(passengerId);
            passengerStudents.add(student);
        }

        Random random = new Random(20261208L);
        LocalDate today = LocalDate.now();
        for (int index = 0; index < passengerIds.size(); index++) {
            long passengerId = passengerIds.get(index);
            boolean student = passengerStudents.get(index);
            Passenger passenger = passengerDao.findById(connection, passengerId);
            PassType type = switch (index % 4) {
                case 0 -> student ? PassType.STUDENT : PassType.DAILY;
                case 1 -> PassType.WEEKLY;
                case 2 -> PassType.MONTHLY;
                default -> student ? PassType.STUDENT : PassType.WEEKLY;
            };
            BigDecimal startBalance = type.getFee().add(new BigDecimal("15.00"));
            LocalDate expiry = today.plusDays(type.getValidityDays());
            long passId = travelPassDao.insert(connection, passengerId, type,
                    startBalance, expiry);
            passTransactionDao.insert(connection, passId, PassTransactionType.PURCHASE,
                    type.getFee(), startBalance);

            // 5 historical trips per passenger = 60 total, dates spaced so expiry stays valid.
            BigDecimal balance = startBalance;
            for (int tripIndex = 0; tripIndex < 5; tripIndex++) {
                int routeIndex = (index + tripIndex) % routeIds.size();
                BigDecimal fare = TripRecord.fareFor(routeBaseFare(routeIndex), passenger);
                LocalDate day = today.minusDays(tripIndex); // trip 0 is today so "Trips today" is non-empty
                LocalDateTime boardedAt = day.atTime(8 + (tripIndex % 3), 15);
                long vehicleId = vehicleOnRoute(vehicleIds, routeIndex, index);
                Long scheduleId = findScheduleId(connection, routeIds.get(routeIndex), vehicleId);
                tripRecordDao.insert(connection, passengerId, passId, routeIds.get(routeIndex),
                        vehicleId, scheduleId, fare, boardedAt);
                balance = balance.subtract(fare);
                passTransactionDao.insert(connection, passId, PassTransactionType.FARE, fare, balance);
            }
            travelPassDao.updateBalance(connection, passId, balance);
        }
    }

    /** Student approval queue, service notices and stop details that the admin/passenger screens read. */
    private void seedFeeds(Connection connection) {
        LocalDateTime now = LocalDateTime.now();
        String r0 = "UCSI - LRT Bandar Tasik Selatan";
        feedsDao.insertAlert(connection, "INFO", "All routes",
                "Reduced weekend timetable during semester break.", "20 Dec – 4 Jan", now.minusHours(30));
        feedsDao.insertAlert(connection, "ACCESS", "MRT Taman Connaught",
                "Lift B out of service. Use Lift A at Exit 2.", "Until 22 Dec", now.minusHours(20));
        feedsDao.insertAlert(connection, "DISRUPTION", "Pasar Seni - KLCC",
                "Road works near Jalan Pasar Seni. Buses diverted.", "Until further notice", now.minusHours(5));
        feedsDao.insertAlert(connection, "DELAY", r0,
                "Heavy traffic at Taman Connaught, expect 6–8 min delays.", "Until 10:00", now.minusHours(1));
        feedsDao.insertStop(connection, new FeedsDao.StopRow("UCSI University", "UCSI University (Block G)",
                80, 1, null, null));
        feedsDao.insertStop(connection, new FeedsDao.StopRow("Taman Connaught", "Taman Connaught (Jln Cerdas)",
                350, 5, null, null));
        feedsDao.insertStop(connection, new FeedsDao.StopRow("MRT Taman Connaught", "MRT Taman Connaught",
                650, 9, "Lift B out", "Lift B out of service — use Exit 2"));
        feedsDao.insertStop(connection, new FeedsDao.StopRow("LRT Bandar Tasik Selatan", "LRT Bandar Tasik Selatan",
                1100, 15, null, null));
    }

    private BigDecimal routeBaseFare(int routeIndex) {
        return switch (routeIndex) {
            case 0 -> new BigDecimal("2.50");
            case 1 -> new BigDecimal("3.20");
            case 2 -> new BigDecimal("2.80");
            default -> new BigDecimal("1.50");
        };
    }

    private List<Long> seedRoutes(Connection connection) {
        // Exactly one UCSI route (UB buses). Rail-only routes use MRT(n), the rest GOKL(n).
        List<Long> ids = new ArrayList<>();
        ids.add(insertRoute(connection, "UCSI - LRT Bandar Tasik Selatan",
                "UCSI University", "LRT Bandar Tasik Selatan",
                new BigDecimal("9.60"), new BigDecimal("2.50"),
                List.of(new RouteStop("UCSI University", 1, 0),
                        new RouteStop("Taman Connaught", 2, 10),
                        new RouteStop("LRT Bandar Tasik Selatan", 3, 30))));
        ids.add(insertRoute(connection, "MRT Taman Connaught - LRT Bandar Tasik Selatan",
                "MRT Taman Connaught", "LRT Bandar Tasik Selatan",
                new BigDecimal("7.80"), new BigDecimal("3.20"),
                List.of(new RouteStop("MRT Taman Connaught", 1, 0),
                        new RouteStop("MRT Maluri", 2, 6),
                        new RouteStop("LRT Bandar Tasik Selatan", 3, 14))));
        ids.add(insertRoute(connection, "LRT Bandar Tasik Selatan - LRT Sri Petaling",
                "LRT Bandar Tasik Selatan", "LRT Sri Petaling",
                new BigDecimal("6.40"), new BigDecimal("2.80"),
                List.of(new RouteStop("LRT Bandar Tasik Selatan", 1, 0),
                        new RouteStop("LRT Bukit Jalil", 2, 8),
                        new RouteStop("LRT Sri Petaling", 3, 15))));
        ids.add(insertRoute(connection, "Pasar Seni - KLCC", "Pasar Seni", "KLCC",
                new BigDecimal("6.90"), new BigDecimal("1.50"),
                List.of(new RouteStop("Pasar Seni", 1, 0),
                        new RouteStop("Bukit Bintang", 2, 12),
                        new RouteStop("KLCC", 3, 25))));
        ids.add(insertRoute(connection, "KL Sentral - Bukit Bintang", "KL Sentral", "Bukit Bintang",
                new BigDecimal("5.20"), new BigDecimal("1.50"),
                List.of(new RouteStop("KL Sentral", 1, 0),
                        new RouteStop("Pasar Seni", 2, 10),
                        new RouteStop("Bukit Bintang", 3, 22))));
        return ids;
    }

    private long insertRoute(Connection connection, String name, String start, String end,
                             BigDecimal distanceKm, BigDecimal baseFare, List<RouteStop> stops) {
        long routeId = routeDao.insert(connection, name, start, end, distanceKm, baseFare);
        for (RouteStop stop : stops) {
            routeDao.insertStop(connection, routeId, stop);
        }
        return routeId;
    }

    /**
     * Fleet naming: UB(n) only on routes to/from UCSI, MRT(n) on the rail-only route, GOKL(n) on the rest.
     * Index into this array is the vehicle; the value is the route index it serves.
     */
    private static final String[] VEHICLE_NAME = {"UB1", "UB2", "UB3", "MRT1", "MRT2", "MRT3", "MRT4",
            "GOKL1", "GOKL2", "GOKL3", "GOKL4"};
    private static final int[] VEHICLE_ROUTE = {0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4};

    private List<Long> seedVehicles(Connection connection, List<Long> routeIds) {
        List<Long> ids = new ArrayList<>();
        for (int k = 0; k < VEHICLE_NAME.length; k++) {
            String name = VEHICLE_NAME[k];
            String route = String.valueOf(routeIds.get(VEHICLE_ROUTE[k]));
            boolean electric = name.startsWith("GOKL");
            long id;
            if (electric) {
                id = vehicleDao.insert(connection,
                        new org.ucsiUni.core.model.ElectricBus("demo-ev-" + name, name, 30, route,
                                VehicleStatus.IN_SERVICE, "UCSI University", 60 + k * 2, "UCSI Depot"));
            } else {
                id = vehicleDao.insert(connection,
                        new org.ucsiUni.core.model.Bus("demo-bus-" + name, name, 40, route,
                                k % 2 == 1 ? VehicleStatus.IDLE : VehicleStatus.IN_SERVICE,
                                VEHICLE_ROUTE[k] >= 3 ? "Pasar Seni" : VEHICLE_ROUTE[k] > 0 ? "LRT Bandar Tasik Selatan" : "UCSI University",
                                name.startsWith("MRT") ? name : "UB-" + (k + 1),
                                name.startsWith("MRT") ? "Electric" : "Diesel"));
            }
            ids.add(id);
        }
        return ids;
    }

    private void seedSchedules(Connection connection, List<Long> routeIds, List<Long> vehicleIds) {
        // Each vehicle runs three departures on its own route, staggered by 5 min per vehicle.
        int[] hours = {6, 7, 8, 9, 12, 17, 18};
        for (int v = 0; v < vehicleIds.size(); v++) {
            for (int slot = 0; slot < 3; slot++) {
                scheduleDao.insert(connection, routeIds.get(VEHICLE_ROUTE[v]), vehicleIds.get(v),
                        LocalTime.of(hours[(v + slot * 2) % hours.length], v * 5 % 60),
                        v % 3 == 0 ? DayType.DAILY : DayType.WEEKDAY);
            }
        }
    }

    private static long vehicleOnRoute(List<Long> vehicleIds, int routeIndex, int salt) {
        List<Long> onRoute = new ArrayList<>();
        for (int k = 0; k < vehicleIds.size(); k++) {
            if (VEHICLE_ROUTE[k] == routeIndex) {
                onRoute.add(vehicleIds.get(k));
            }
        }
        return onRoute.get(salt % onRoute.size());
    }

    private Long findScheduleId(Connection connection, long routeId, long vehicleId) {
        var schedules = scheduleDao.findByRouteId(connection, routeId);
        for (var schedule : schedules) {
            if (vehicleId == parseLong(schedule.getVehicle().getVehicleId())) {
                return parseLong(schedule.getScheduleId());
            }
        }
        return schedules.isEmpty() ? null : parseLong(schedules.get(0).getScheduleId());
    }

    private static long parseLong(String value) {
        return Long.parseLong(value);
    }
}

package org.ucsiUni.integration;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.model.Bus;
import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.core.service.AdminService;
import org.ucsiUni.core.service.AuthService;
import org.ucsiUni.core.service.PassService;
import org.ucsiUni.core.service.RouteScheduleService;
import org.ucsiUni.core.service.TripService;
import org.ucsiUni.security.LoginThrottle;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.security.Session;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Balance concurrency (C6, core of AC-A2): N threads hammer
 * TripService.recordTrip on the SAME pass. The pass row is locked with
 * SELECT ... FOR UPDATE inside one JDBC transaction, so successes must be
 * exactly floor(startBalance / fare), the final balance must be
 * startBalance - successes * fare (scale 2), never negative, and no
 * double-spend may occur. Three rounds with fresh passengers per round.
 *
 * Capacity interference is removed by giving every attempt its own
 * schedule (different schedule_id) on one high-capacity vehicle, so only
 * the balance lock decides who succeeds.
 */
class BalanceConcurrencyTest extends IntegrationTestBase {

    private static final int THREADS = 12;
    private static final long EXECUTOR_TIMEOUT_SECONDS = 120;

    @Test
    void concurrentTripsOnSamePassNeverDoubleSpend() throws Exception {
        for (int round = 1; round <= 3; round++) {
            runRound(round);
        }
    }

    private void runRound(int round) throws Exception {
        Session admin = loginAdmin();
        String marker = "conc-" + System.nanoTime() + "-" + round;
        // Fresh passenger via the real registration path (own email per round).
        AuthService registrar = new AuthService(database(), new PasswordHasher(), new LoginThrottle());
        registrar.registerPassenger(marker + "@pts.local", "ConcPass1234", "Concurrency " + round,
                "0123456789", false, null, null);
        Session passenger = registrar.login(marker + "@pts.local", "ConcPass1234");

        RouteScheduleService routeSchedule = new RouteScheduleService(database());
        Route route = routeSchedule.listRoutes().stream()
                .filter(r -> r.getBaseFare().compareTo(new BigDecimal("2.50")) == 0)
                .findFirst().orElseGet(() -> routeSchedule.listRoutes().get(0));
        BigDecimal fare = new TripService(database())
                .calculateFare(route, passenger.getPassenger()).setScale(2, RoundingMode.HALF_UP);
        // Exact expectation: balance supports K trips and a remainder < fare.
        int expectedSuccesses = 4;
        BigDecimal remainder = new BigDecimal("1.00").setScale(2);
        if (remainder.compareTo(fare) >= 0) {
            remainder = fare.subtract(new BigDecimal("0.50")).setScale(2);
        }
        BigDecimal startBalance = fare.multiply(BigDecimal.valueOf(expectedSuccesses))
                .add(remainder).setScale(2, RoundingMode.HALF_UP);

        // Set the exact starting balance through the real service paths:
        // buyPass (MONTHLY fee 35.00) then topUp adjusts... topUp only adds,
        // so instead seed the exact balance with a direct UPDATE on the
        // *_test schema (documented fast-setup; the concurrent path under
        // test stays 100% real service code). Balance is verified via service after.
        PassService passService = new PassService(database());
        passService.buyPass(passenger, PassType.MONTHLY);
        setBalanceExactly(passenger.getPassenger().getPassengerId(), startBalance);
        Session freshPassenger = registrar.login(marker + "@pts.local", "ConcPass1234");
        assertEquals(startBalance,
                freshPassenger.getPassenger().getTravelPass().getBalance().setScale(2),
                "setup balance must be exactly " + startBalance + " before the race");

        // High-capacity vehicle + one distinct schedule per thread.
        AdminService adminService = new AdminService(database());
        Bus bus = new Bus("conc-bus-" + round, "Concurrency Bus " + round, 1000,
                route.getRouteId(), VehicleStatus.IN_SERVICE, "UCSI University",
                "CN-" + round, "Diesel");
        TransportVehicle vehicle = adminService.createVehicle(admin, bus);
        List<String> scheduleIds = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            Schedule s = adminService.createSchedule(admin, route.getRouteId(), vehicle.getVehicleId(),
                    LocalTime.of(6, 0).plusMinutes(i), DayType.DAILY);
            scheduleIds.add(s.getScheduleId());
        }

        TripService tripService = new TripService(database());
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();
        CountDownLatch startGun = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            final String scheduleId = scheduleIds.get(i);
            futures.add(pool.submit(() -> {
                try {
                    startGun.await(10, TimeUnit.SECONDS);
                    tripService.recordTrip(freshPassenger, route.getRouteId(), scheduleId,
                            vehicle.getVehicleId(), LocalDateTime.now());
                    successes.incrementAndGet();
                } catch (RuntimeException e) {
                    String msg = String.valueOf(e.getMessage());
                    if (msg.contains("Insufficient pass balance")) {
                        insufficient.incrementAndGet();
                    } else {
                        throw new IllegalStateException(
                                "Unexpected recordTrip failure (not balance): " + msg, e);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted before start", e);
                }
                return null;
            }));
        }
        startGun.countDown();
        pool.shutdown();
        boolean finished = pool.awaitTermination(EXECUTOR_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertTrue(finished,
                "round " + round + ": executor did not finish within "
                        + EXECUTOR_TIMEOUT_SECONDS + "s (possible deadlock)");
        for (Future<?> future : futures) {
            future.get(5, TimeUnit.SECONDS);
        }

        assertEquals(expectedSuccesses, successes.get(),
                "round " + round + ": exactly floor(" + startBalance + " / " + fare
                        + ") trips may succeed");
        assertEquals(THREADS - expectedSuccesses, insufficient.get(),
                "all losing threads must fail with insufficient balance, not capacity/other errors");

        Session reloaded = registrar.login(marker + "@pts.local", "ConcPass1234");
        BigDecimal stored = reloaded.getPassenger().getTravelPass().getBalance()
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal expectedFinal = startBalance
                .subtract(fare.multiply(BigDecimal.valueOf(successes.get())))
                .setScale(2, RoundingMode.HALF_UP);
        assertEquals(expectedFinal, stored,
                "round " + round + ": no double-spend; final balance must equal"
                        + " start - successes*fare exactly");
        assertTrue(stored.compareTo(BigDecimal.ZERO) >= 0,
                "round " + round + ": final balance must never be negative, was " + stored);
        assertEquals(remainder, stored,
                "round " + round + ": leftover must be the unspendable remainder");
    }

    /** Direct exact-balance setup on the disposable *_test schema (see class Javadoc). */
    private void setBalanceExactly(String passengerId, BigDecimal balance) {
        try (Connection connection = database().getConnection();
             PreparedStatement ps = connection.prepareStatement(
                     "UPDATE travel_passes SET balance = ? WHERE passenger_id = ?")) {
            ps.setBigDecimal(1, balance);
            ps.setLong(2, Long.parseLong(passengerId));
            int updated = ps.executeUpdate();
            if (updated != 1) {
                fail("setup: expected exactly 1 pass row updated, got " + updated);
            }
        } catch (Exception e) {
            throw new IllegalStateException("setup balance update failed", e);
        }
    }

    @SuppressWarnings("unused")
    private BigDecimal readStoredBalance(String passengerId) {
        try (Connection connection = database().getConnection();
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT balance FROM travel_passes WHERE passenger_id = ?")) {
            ps.setLong(1, Long.parseLong(passengerId));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : null;
            }
        } catch (Exception e) {
            throw new IllegalStateException("balance read failed", e);
        }
    }
}

package org.ucsiUni.integration;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.model.Bus;
import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.PassTransaction;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.core.service.AdminService;
import org.ucsiUni.core.service.PassService;
import org.ucsiUni.core.service.RouteScheduleService;
import org.ucsiUni.core.service.TripService;
import org.ucsiUni.security.Session;
import org.ucsiUni.shared.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pass lifecycle over the REAL services: buyPass, topUp incl. minimum
 * rejection, recordTrip deducting balance + persisting trip + FARE,
 * voidTrip refunding balance + REFUND, transaction-history consistency
 * (balanceAfter of the last transaction equals the stored balance), and
 * student vs regular fare math through getDiscountRate.
 */
class IntegrationPassTripTest extends IntegrationTestBase {

    @Test
    void buyTopUpRecordTripVoidTripLifecycleKeepsLedgerConsistent() {
        Session admin = loginAdmin();
        Session passenger = loginRegular();
        PassService passService = new PassService(database());
        TripService tripService = new TripService(database());
        RouteScheduleService routeSchedule = new RouteScheduleService(database());

        // --- buyPass on a passenger who already owns a pass renews type+expiry
        // and keeps the balance (PassService.buyOrRenew existing-pass branch).
        BigDecimal beforeBuy = reloadPassenger(passenger).getTravelPass().getBalance();
        var bought = passService.buyPass(passenger, PassType.MONTHLY);
        assertEquals(PassType.MONTHLY, bought.getPassType());
        assertEquals(beforeBuy.setScale(2), bought.getBalance().setScale(2),
                "renewing an existing pass must not change its balance");
        BigDecimal balanceStart = reloadPassenger(passenger).getTravelPass().getBalance();

        // --- topUp: below RM5 rejected; RM25 accepted; history last balanceAfter == stored.
        ValidationException rejected = assertThrows(ValidationException.class,
                () -> passService.topUp(passenger, new BigDecimal("4.99")));
        assertTrue(rejected.getMessage().contains("RM5.00"));
        passService.topUp(passenger, new BigDecimal("25.00"));
        BigDecimal afterTopUp = reloadPassenger(passenger).getTravelPass().getBalance();
        assertEquals(balanceStart.add(new BigDecimal("25.00")).setScale(2), afterTopUp.setScale(2));
        List<PassTransaction> history = passService.transactionHistory(passenger);
        assertTrue(!history.isEmpty());
        assertEquals(afterTopUp.setScale(2),
                history.get(history.size() - 1).getBalanceAfter().setScale(2),
                "last balanceAfter must equal the stored balance after topUp");

        // --- recordTrip: picks the first route, its first schedule, a large vehicle.
        Route route = routeSchedule.listRoutes().get(0);
        List<Schedule> schedules = routeSchedule.schedulesForRoute(route.getRouteId());
        assertTrue(!schedules.isEmpty(), "route must have schedules");
        Schedule schedule = schedules.get(0);
        TransportVehicle vehicle = schedule.getVehicle();
        // Guard capacity interference: if the schedule vehicle is small, swap
        // to the largest vehicle overall for this one trip.
        if (vehicle.getCapacity() < 40) {
            vehicle = routeSchedule.vehicles().stream()
                    .max(java.util.Comparator.comparingInt(TransportVehicle::getCapacity))
                    .orElseThrow();
        }
        BigDecimal expectedFare = tripService.calculateFare(route, passenger.getPassenger());
        TripRecord trip = tripService.recordTrip(passenger, route.getRouteId(),
                schedule.getScheduleId(), vehicle.getVehicleId(), LocalDateTime.now());
        assertNotNull(trip.getTripId());
        assertEquals(expectedFare.setScale(2), trip.getFare().setScale(2));
        BigDecimal afterTrip = reloadPassenger(passenger).getTravelPass().getBalance();
        assertEquals(afterTopUp.subtract(expectedFare).setScale(2), afterTrip.setScale(2),
                "recordTrip must deduct exactly the fare from the stored balance");
        assertTrue(tripService.myTrips(passenger).stream()
                        .anyMatch(t -> t.getTripId().equals(trip.getTripId())),
                "recorded trip must persist and appear in myTrips");
        List<PassTransaction> fares = passService.transactionHistory(passenger, PassTransactionType.FARE);
        assertTrue(fares.stream().anyMatch(tx -> tx.getBalanceAfter().compareTo(afterTrip) == 0
                        && tx.getAmount().compareTo(expectedFare) == 0),
                "a FARE transaction must record the deduction with balanceAfter");

        // --- voidTrip (admin): balance restored, REFUND recorded, trip flagged voided.
        TripRecord voided = tripService.voidTrip(admin, trip.getTripId());
        assertTrue(voided.isVoided());
        BigDecimal afterVoid = reloadPassenger(passenger).getTravelPass().getBalance();
        assertEquals(afterTopUp.setScale(2), afterVoid.setScale(2),
                "voidTrip must refund the fare back to the pre-trip balance");
        List<PassTransaction> refunds = passService.transactionHistory(passenger, PassTransactionType.REFUND);
        assertTrue(refunds.stream().anyMatch(tx -> tx.getAmount().compareTo(expectedFare) == 0
                        && tx.getBalanceAfter().compareTo(afterVoid) == 0),
                "a REFUND transaction must record the refund with balanceAfter");
        List<PassTransaction> fullHistory = passService.transactionHistory(passenger);
        assertEquals(afterVoid.setScale(2),
                fullHistory.get(fullHistory.size() - 1).getBalanceAfter().setScale(2),
                "last balanceAfter must equal the stored balance after void");
    }

    @Test
    void studentFareIsTwentyPercentDiscountedVersusRegular() {
        TripService tripService = new TripService(database());
        RouteScheduleService routeSchedule = new RouteScheduleService(database());
        Route route = routeSchedule.listRoutes().stream()
                .filter(r -> r.getBaseFare().compareTo(new BigDecimal("2.50")) == 0)
                .findFirst().orElseGet(() -> routeSchedule.listRoutes().get(0));
        Session regular = loginRegular();
        Session student = loginStudent();
        BigDecimal regularFare = tripService.calculateFare(route, regular.getPassenger());
        BigDecimal studentFare = tripService.calculateFare(route, student.getPassenger());
        assertEquals(route.getBaseFare().setScale(2), regularFare.setScale(2));
        BigDecimal expectedStudent = route.getBaseFare()
                .multiply(new BigDecimal("0.80")).setScale(2, java.math.RoundingMode.HALF_UP);
        assertEquals(expectedStudent, studentFare.setScale(2),
                "student fare must be base fare minus 20% via getDiscountRate");
    }

    @Test
    void adminCanCreateLargeVehicleForConcurrencyAndCapacityChecks() {
        // Probe that AdminService CRUD works and a high-capacity vehicle can be
        // created (used by the concurrency test design); kept side-effect small.
        Session admin = loginAdmin();
        var adminService = new AdminService(database());
        Bus bus = new Bus("it-bus-probe", "IT Probe Bus", 40, null,
                VehicleStatus.IN_SERVICE, "UCSI University", "IT-1", "Diesel");
        TransportVehicle created = adminService.createVehicle(admin, bus);
        assertNotNull(created.getVehicleId());
        assertEquals(40, created.getCapacity());
        assertEquals("Bus", created.getVehicleType());
    }
}

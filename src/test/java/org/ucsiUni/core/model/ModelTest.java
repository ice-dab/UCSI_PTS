package org.ucsiUni.core.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.ucsiUni.core.model.TransportVehicle;

/**
 * TDD test suite for core.model.
 * Tests are written to fail (RED) before implementation (GREEN).
 */

class ModelTest {

    @Test
    void testTransportVehicleIsAbstract() {
        assertTrue(Modifier.isAbstract(TransportVehicle.class.getModifiers()),
                "TransportVehicle should be abstract");
    }

    @Test
    void testBusIsTransportVehicle() {
        assertTrue(TransportVehicle.class.isAssignableFrom(Bus.class),
                "Bus should be a subclass of TransportVehicle");
    }

    @Test
    void testElectricBusIsTransportVehicle() {
        assertTrue(TransportVehicle.class.isAssignableFrom(ElectricBus.class),
                "ElectricBus should be a subclass of TransportVehicle");
    }

    @Test
    void testStudentPassengerIsPassenger() {
        assertTrue(Passenger.class.isAssignableFrom(StudentPassenger.class),
                "StudentPassenger should be a subclass of Passenger");
    }

    @Test
    void testOnlyTransportVehicleImplementsTrackable() {
        assertTrue(Trackable.class.isAssignableFrom(TransportVehicle.class),
                "TransportVehicle should implement Trackable");
        assertTrue(Trackable.class.isAssignableFrom(Bus.class),
                "Bus should implement Trackable");
        assertTrue(Trackable.class.isAssignableFrom(ElectricBus.class),
                "ElectricBus should implement Trackable");
        assertFalse(Trackable.class.isAssignableFrom(Passenger.class),
                "Passenger should NOT implement Trackable");
        assertFalse(Trackable.class.isAssignableFrom(StudentPassenger.class),
                "StudentPassenger should NOT implement Trackable");
        assertFalse(Trackable.class.isAssignableFrom(TravelPass.class),
                "TravelPass should NOT implement Trackable");
    }

    @Test
    void testFleetPolymorphicGetVehicleType() {
        Bus bus = new Bus("b1", "Bus A", 50, "R1", VehicleStatus.IN_SERVICE, "Loc1", "B01", "Diesel");
        ElectricBus eb = new ElectricBus("e1", "EV X", 30, "R2", VehicleStatus.CHARGING, "Loc2", 85, "StationA");
        List<TransportVehicle> fleet = Arrays.asList(bus, eb);
        List<String> types = fleet.stream().map(TransportVehicle::getVehicleType).toList();
        assertTrue(types.contains("Bus"));
        assertTrue(types.contains("ElectricBus"));
    }

    @Test
        void testElectricBusGetStatusIncludesBattery() {
            ElectricBus eb = new ElectricBus("E1", "EV X", 30, "R2", VehicleStatus.CHARGING, "Loc2", 85, "StationA");
            String status = eb.getStatus();
            assertTrue(status.contains("CHARGING"));
            assertTrue(status.contains("Battery: 85%"));
        }

    @Test
    void testPassengerDiscountRateDefaultZero() {
        TravelPass pass = new TravelPass("p1", PassType.DAILY, new BigDecimal("10.00"),
                LocalDate.now().plusDays(1), "p1");
        Passenger p = new Passenger("P1", "John", "john@example.com", "123");
        assertEquals(BigDecimal.ZERO, p.getDiscountRate());
    }

    @Test
    void testStudentDiscountRate() {
        TravelPass pass = new TravelPass("p2", PassType.STUDENT, new BigDecimal("30.00"),
                LocalDate.now().plusDays(1), "s1");
        StudentPassenger sp = new StudentPassenger("S1", "Alice", "alice@uni.edu", "456",
                pass, "sid", "uni", new BigDecimal("0.20"));
        assertEquals(new BigDecimal("0.20"), sp.getDiscountRate());
    }

    @Test
    void testTravelPassDeductFareSuccess() {
        TravelPass pass = new TravelPass("p1", PassType.DAILY, new BigDecimal("10.00"),
                LocalDate.now().plusDays(1), "p1");
        assertTrue(pass.deductFare(new BigDecimal("2.00")));
        assertEquals(new BigDecimal("8.00"), pass.getBalance());
    }

    @Test
    void testTravelPassDeductFareInsufficientBalance() {
        TravelPass pass = new TravelPass("p1", PassType.DAILY, new BigDecimal("1.00"),
                LocalDate.now().plusDays(1), "p1");
        assertFalse(pass.deductFare(new BigDecimal("2.00")));
        assertEquals(new BigDecimal("1.00"), pass.getBalance());
    }

    @Test
    void testTravelPassDeductFareExpired() {
        TravelPass pass = new TravelPass("p1", PassType.DAILY, new BigDecimal("5.00"),
                LocalDate.of(2020, 1, 1), "p1");
        assertFalse(pass.deductFare(new BigDecimal("2.00")));
    }

    @Test
    void testTravelPassTopUp() {
        TravelPass pass = new TravelPass("p1", PassType.DAILY, new BigDecimal("5.00"),
                LocalDate.now().plusDays(1), "p1");
        pass.topUp(new BigDecimal("5.00"));
        assertEquals(new BigDecimal("10.00"), pass.getBalance());
    }

    @Test
    void testTravelPassIsExpired() {
        TravelPass pass1 = new TravelPass("p1", PassType.DAILY, new BigDecimal("5.00"),
                LocalDate.now().minusDays(1), "p1");
        assertTrue(pass1.isExpired());
        TravelPass pass2 = new TravelPass("p2", PassType.DAILY, new BigDecimal("5.00"),
                LocalDate.now().plusDays(1), "p1");
        assertFalse(pass2.isExpired());
    }

    @Test
    void testPassTypeFeesAndValidity() {
        assertEquals(new BigDecimal("2.00"), PassType.DAILY.getFee());
        assertEquals(1, PassType.DAILY.getValidityDays());
        assertEquals(new BigDecimal("10.00"), PassType.WEEKLY.getFee());
        assertEquals(7, PassType.WEEKLY.getValidityDays());
        assertEquals(new BigDecimal("35.00"), PassType.MONTHLY.getFee());
        assertEquals(30, PassType.MONTHLY.getValidityDays());
        assertEquals(new BigDecimal("20.00"), PassType.STUDENT.getFee());
        assertEquals(30, PassType.STUDENT.getValidityDays());
    }

    @Test
    void testTripRecordCalculateFarePolymorphic() {
        Passenger regular = new Passenger("P1", "John", "john@test.com", "123");
        TravelPass spass = new TravelPass("p2", PassType.STUDENT, new BigDecimal("30.00"),
                LocalDate.now().plusDays(1), "s1");
        StudentPassenger student = new StudentPassenger("S1", "Alice", "alice@test.com", "456",
                spass, "sid", "uni", new BigDecimal("0.20"));
        Route route = new Route("R1", "Route A", "Start", "End",
                List.of(), BigDecimal.ZERO, new BigDecimal("10.00"));
        Bus bus = new Bus("b1", "Bus", 10, null, VehicleStatus.IDLE, "Loc", "123", "type");
        Schedule schedule = new Schedule("sch1", route, bus, LocalTime.of(9, 0), DayType.WEEKDAY);
        TripRecord trip1 = new TripRecord("T1", regular, route, bus, schedule,
                LocalDateTime.now(), BigDecimal.ZERO, false);
        BigDecimal fare1 = trip1.calculateFare();
        assertEquals(new BigDecimal("10.00"), fare1);
        TripRecord trip2 = new TripRecord("T2", student, route, bus, schedule,
                LocalDateTime.now(), BigDecimal.ZERO, false);
        BigDecimal fare2 = trip2.calculateFare();
        assertEquals(new BigDecimal("8.00"), fare2.setScale(2));
    }

    @Test
    void testAccountRole() {
        Account admin = new Account("A1", "admin@uni.edu", Role.ADMIN);
        Account passenger = new Account("P1", "user@uni.edu", Role.PASSENGER);
        assertEquals(Role.ADMIN, admin.getRole());
        assertEquals(Role.PASSENGER, passenger.getRole());
    }

    @Test
    void testVehicleStatus() {
        VehicleStatus IN_SERVICE = VehicleStatus.IN_SERVICE;
        VehicleStatus IDLE = VehicleStatus.IDLE;
        VehicleStatus MAINTENANCE = VehicleStatus.MAINTENANCE;
        VehicleStatus CHARGING = VehicleStatus.CHARGING;
        assertEquals(IN_SERVICE, IN_SERVICE);
        assertEquals(IDLE, IDLE);
        assertEquals(MAINTENANCE, MAINTENANCE);
        assertEquals(CHARGING, CHARGING);
    }

    @Test
    void testRouteStop() {
        RouteStop stop = new RouteStop("Stop1", 1, 5);
        assertEquals("Stop1", stop.getName());
        assertEquals(1, stop.getSequence());
        assertEquals(5, stop.getOffsetMinutes());
    }

    @Test
    void testScheduleEtaAt() {
        Route route = new Route("R1", "R", "A", "B", List.of(),
                BigDecimal.ZERO, BigDecimal.ZERO);
        Bus bus = new Bus("b1", "Bus", 10, null, VehicleStatus.IDLE, "Loc", "123", "type");
        Schedule schedule = new Schedule("s1", route, bus, LocalTime.of(10, 0), DayType.WEEKDAY);
        LocalTime eta = schedule.etaAt(new RouteStop("StopA", 1, 30));
        assertEquals(LocalTime.of(10, 30), eta);
    }
}
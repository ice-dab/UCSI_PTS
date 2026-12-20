package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a trip record.
 */
public class TripRecord {

    private final String tripId;
    private final Passenger passenger;
    private final Route route;
    private final TransportVehicle vehicle;
    private final Schedule schedule; // nullable
    private final LocalDateTime boardedAt;
    private BigDecimal fare;
    private boolean voided;

    public TripRecord(String tripId, Passenger passenger, Route route,
                      TransportVehicle vehicle, Schedule schedule,
                      LocalDateTime boardedAt, BigDecimal fare, boolean voided) {
        this.tripId = Objects.requireNonNull(tripId);
        this.passenger = Objects.requireNonNull(passenger);
        this.route = Objects.requireNonNull(route);
        this.vehicle = Objects.requireNonNull(vehicle);
        this.schedule = schedule;
        this.boardedAt = Objects.requireNonNull(boardedAt);
        this.fare = fare;
        this.voided = voided;
    }

    /** Single source of truth for fare math; service and seed code must call this. */
    public static BigDecimal fareFor(BigDecimal baseFare, Passenger passenger) {
        // base fare times (1 - passenger.getDiscountRate())
        BigDecimal discountFactor = BigDecimal.ONE.subtract(passenger.getDiscountRate());
        return baseFare.multiply(discountFactor).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateFare() {
        return fareFor(route.getBaseFare(), passenger);
    }

    public String printReceipt() {
        return "Trip Record\nPassenger: " + passenger.getName()
                + "\nRoute: " + route.getRouteName()
                + "\nFare: RM " + fare.setScale(2, RoundingMode.HALF_UP);
    }

    // Getters
    public String getTripId() { return tripId; }
    public Passenger getPassenger() { return passenger; }
    public Route getRoute() { return route; }
    public TransportVehicle getVehicle() { return vehicle; }
    public Schedule getSchedule() { return schedule; }
    public LocalDateTime getBoardedAt() { return boardedAt; }
    public BigDecimal getFare() { return fare; }
    public boolean isVoided() { return voided; }
}
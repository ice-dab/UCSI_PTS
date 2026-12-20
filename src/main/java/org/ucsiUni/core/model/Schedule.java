package org.ucsiUni.core.model;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Represents a schedule for a route and vehicle.
 */
public class Schedule {

    private final String scheduleId;
    private final Route route;
    private final TransportVehicle vehicle;
    private final LocalTime departureTime;
    private final DayType dayType;

    public Schedule(String scheduleId, Route route, TransportVehicle vehicle,
                    LocalTime departureTime, DayType dayType) {
        this.scheduleId = Objects.requireNonNull(scheduleId);
        this.route = Objects.requireNonNull(route);
        this.vehicle = Objects.requireNonNull(vehicle);
        this.departureTime = Objects.requireNonNull(departureTime);
        this.dayType = Objects.requireNonNull(dayType);
    }

    public LocalTime etaAt(RouteStop stop) {
        return departureTime.plusMinutes(stop.getOffsetMinutes());
    }

    public String getScheduleId() {
        return scheduleId;
    }

    public Route getRoute() {
        return route;
    }

    public TransportVehicle getVehicle() {
        return vehicle;
    }

    public LocalTime getDepartureTime() {
        return departureTime;
    }

    public DayType getDayType() {
        return dayType;
    }
}
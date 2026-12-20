package org.ucsiUni.core.model;

import java.util.Objects;

/**
 * Represents a regular bus.
 */
public class Bus extends TransportVehicle {

    private final String busNumber;
    private final String fuelType;

    public Bus(String vehicleId, String vehicleName, int capacity,
              String currentRoute, VehicleStatus status, String lastLocation,
              String busNumber, String fuelType) {
        super(vehicleId, vehicleName, capacity, currentRoute, status, lastLocation);
        this.busNumber = Objects.requireNonNull(busNumber);
        this.fuelType = Objects.requireNonNull(fuelType);
    }

    @Override
    public String getVehicleType() {
        return "Bus";
    }

    public String getBusNumber() {
        return busNumber;
    }

    public String getFuelType() {
        return fuelType;
    }
}
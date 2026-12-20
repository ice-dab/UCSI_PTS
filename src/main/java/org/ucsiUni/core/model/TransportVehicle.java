package org.ucsiUni.core.model;

import java.util.Objects;

/**
 * Abstract base class for all transport vehicles.
 * Implements Trackable interface.
 */
public abstract class TransportVehicle implements Trackable {

    private final String vehicleId;
    private final String vehicleName;
    private final int capacity;
    private final String currentRoute; // nullable
    private VehicleStatus status;
    private String lastLocation;

    public TransportVehicle(String vehicleId, String vehicleName, int capacity,
                           String currentRoute, VehicleStatus status, String lastLocation) {
        this.vehicleId = Objects.requireNonNull(vehicleId);
        this.vehicleName = Objects.requireNonNull(vehicleName);
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacity = capacity;
        this.currentRoute = currentRoute;
        this.status = Objects.requireNonNull(status);
        this.lastLocation = Objects.requireNonNull(lastLocation);
    }

    /**
     * Returns the type of vehicle, e.g., "BUS" or "ELECTRIC_BUS".
     */
    public abstract String getVehicleType();

    @Override
    public String getStatus() {
        return status.name();
    }

    @Override
    public String getLocation() {
        return lastLocation;
    }

    public void setLocation(String location) {
        this.lastLocation = Objects.requireNonNull(location);
    }

    public void setStatus(VehicleStatus status) {
        this.status = Objects.requireNonNull(status);
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public String getVehicleName() {
        return vehicleName;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getCurrentRoute() {
        return currentRoute;
    }

    /**
     * Returns a human-readable description of the vehicle.
     */
    public String displayInfo() {
        return vehicleName + " [" + getVehicleType() + "] at " + lastLocation + " (" + status.name() + ")";
    }
}
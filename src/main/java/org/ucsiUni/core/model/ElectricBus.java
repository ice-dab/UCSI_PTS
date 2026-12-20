package org.ucsiUni.core.model;

import java.util.Objects;

/**
 * Represents an electric bus with battery tracking.
 */
public class ElectricBus extends TransportVehicle {

    private int batteryLevel;
    private String chargingStation;

    public ElectricBus(String vehicleId, String vehicleName, int capacity,
                      String currentRoute, VehicleStatus status, String lastLocation,
                      int batteryLevel, String chargingStation) {
        super(vehicleId, vehicleName, capacity, currentRoute, status, lastLocation);
        if (batteryLevel < 0 || batteryLevel > 100) {
            throw new IllegalArgumentException("batteryLevel must be between 0 and 100");
        }
        this.batteryLevel = batteryLevel;
        this.chargingStation = chargingStation;
    }

    @Override
    public String getVehicleType() {
        return "ElectricBus";
    }

    public int getBatteryLevel() {
        return batteryLevel;
    }

    public void setBatteryLevel(int level) {
        if (level < 0 || level > 100) {
            throw new IllegalArgumentException("batteryLevel must be between 0 and 100");
        }
        this.batteryLevel = level;
    }

    public String getChargingStation() {
        return chargingStation;
    }

    public void setChargingStation(String station) {
        this.chargingStation = station;
    }

    @Override
    public String getStatus() {
        // Include battery info with BATTERY:
        return super.getStatus() + " (Battery: " + batteryLevel + "%)";
    }
}
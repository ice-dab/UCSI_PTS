package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.core.model.Bus;
import org.ucsiUni.core.model.ElectricBus;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Access to vehicles (single table). Column vehicle_type is BUS / ELECTRIC_BUS
 * while the model returns "Bus" / "ElectricBus" from getVehicleType().
 */
public class VehicleDao extends DaoBase {

    private static final String SELECT_VEHICLE =
            "SELECT id, vehicle_type, vehicle_name, capacity, status, last_location, current_route_id, "
                    + "bus_number, fuel_type, battery_level, charging_station FROM vehicles";

    public VehicleDao(Database database) {
        super(database);
    }

    public List<TransportVehicle> findAll() {
        try (Connection connection = database.getConnection()) {
            return findAll(connection);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public List<TransportVehicle> findAll(Connection connection) {
        return query(connection, SELECT_VEHICLE + " ORDER BY id", rs -> mapRow(rs));
    }

    public TransportVehicle findById(Connection connection, long vehicleId) {
        return queryOne(connection, SELECT_VEHICLE + " WHERE id = ?", rs -> mapRow(rs), vehicleId);
    }

    public long insert(Connection connection, TransportVehicle vehicle) {
        if (vehicle instanceof ElectricBus electric) {
            return insertElectric(connection, vehicle, electric);
        }
        if (vehicle instanceof Bus bus) {
            return insertBus(connection, vehicle, bus);
        }
        throw new org.ucsiUni.shared.AppException("Unsupported vehicle type: " + vehicle.getVehicleType());
    }

    private long insertBus(Connection connection, TransportVehicle vehicle, Bus bus) {
        return insert(connection,
                "INSERT INTO vehicles (vehicle_type, vehicle_name, capacity, status, "
                        + "last_location, current_route_id, bus_number, fuel_type) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "BUS", vehicle.getVehicleName(), vehicle.getCapacity(),
                plainStatus(vehicle), vehicle.getLocation(),
                parseIdOrNull(vehicle.getCurrentRoute()),
                bus.getBusNumber(), bus.getFuelType());
    }

    private long insertElectric(Connection connection, TransportVehicle vehicle, ElectricBus electric) {
        return insert(connection,
                "INSERT INTO vehicles (vehicle_type, vehicle_name, capacity, status, "
                        + "last_location, current_route_id, battery_level, charging_station) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "ELECTRIC_BUS", vehicle.getVehicleName(), vehicle.getCapacity(),
                plainStatus(vehicle), vehicle.getLocation(),
                parseIdOrNull(vehicle.getCurrentRoute()),
                electric.getBatteryLevel(), electric.getChargingStation());
    }

    public void update(Connection connection, long vehicleId, String vehicleName, int capacity,
                       VehicleStatus status, String lastLocation, String currentRouteId) {
        update(connection,
                "UPDATE vehicles SET vehicle_name = ?, capacity = ?, status = ?, "
                        + "last_location = ?, current_route_id = ? WHERE id = ?",
                vehicleName, capacity, status.name(), lastLocation,
                parseIdOrNull(currentRouteId), vehicleId);
    }

    public void updateElectricDetails(Connection connection, long vehicleId, int batteryLevel,
                                      String chargingStation) {
        update(connection,
                "UPDATE vehicles SET battery_level = ?, charging_station = ? WHERE id = ?",
                batteryLevel, chargingStation, vehicleId);
    }

    public void updateBusDetails(Connection connection, long vehicleId, String busNumber, String fuelType) {
        update(connection,
                "UPDATE vehicles SET bus_number = ?, fuel_type = ? WHERE id = ?",
                busNumber, fuelType, vehicleId);
    }

    public void delete(Connection connection, long vehicleId) {
        update(connection, "DELETE FROM vehicles WHERE id = ?", vehicleId);
    }

    public long countByStatus(Connection connection, VehicleStatus status) {
        Long count = queryOne(connection,
                "SELECT COUNT(*) FROM vehicles WHERE status = ?",
                rs -> rs.getLong(1), status.name());
        return count == null ? 0L : count;
    }

    public long count(Connection connection) {
        Long count = queryOne(connection, "SELECT COUNT(*) FROM vehicles", rs -> rs.getLong(1));
        return count == null ? 0L : count;
    }

    /** ElectricBus.getStatus() appends battery text, but the column stores only the enum name. */
    private String plainStatus(TransportVehicle vehicle) {
        String status = vehicle.getStatus();
        int cut = status.indexOf(" (");
        return cut >= 0 ? status.substring(0, cut) : status;
    }

    public TransportVehicle mapRow(ResultSet rs) throws SQLException {
        String vehicleId = id(rs.getLong("id"));
        String name = rs.getString("vehicle_name");
        int capacity = rs.getInt("capacity");
        Long routeId = rs.getObject("current_route_id", Long.class);
        String currentRoute = routeId == null ? null : id(routeId);
        VehicleStatus status = VehicleStatus.valueOf(rs.getString("status"));
        String location = rs.getString("last_location");
        String type = rs.getString("vehicle_type");
        if ("ELECTRIC_BUS".equals(type)) {
            int battery = rs.getObject("battery_level", Integer.class) == null
                    ? 100 : rs.getInt("battery_level");
            return new ElectricBus(vehicleId, name, capacity, currentRoute, status,
                    location == null ? "" : location, battery, rs.getString("charging_station"));
        }
        return new Bus(vehicleId, name, capacity, currentRoute, status,
                location == null ? "" : location,
                rs.getString("bus_number"), rs.getString("fuel_type"));
    }
}

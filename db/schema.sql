-- pts_db schema: idempotent, flat statements only (SchemaInstaller executes via JDBC).
-- Money is DECIMAL(10,2); all ids are BIGINT AUTO_INCREMENT mapped to String ids in models.

CREATE TABLE IF NOT EXISTS accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(190) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_accounts_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- passenger_type mirrors Passenger/StudentPassenger inheritance (single-table inheritance).
CREATE TABLE IF NOT EXISTS passengers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    passenger_type VARCHAR(20) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    phone VARCHAR(30) NULL,
    student_id VARCHAR(50) NULL,
    university VARCHAR(120) NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_passengers_account_id (account_id),
    UNIQUE KEY uq_passengers_student_id (student_id),
    KEY idx_passengers_account_id (account_id),
    CONSTRAINT fk_passengers_account FOREIGN KEY (account_id) REFERENCES accounts (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- One pass per passenger keeps balance updates unambiguous (SELECT ... FOR UPDATE on one row).
CREATE TABLE IF NOT EXISTS travel_passes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    passenger_id BIGINT NOT NULL,
    pass_type VARCHAR(20) NOT NULL,
    balance DECIMAL(10,2) NOT NULL,
    expiry_date DATE NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_travel_passes_passenger_id (passenger_id),
    KEY idx_travel_passes_passenger_id (passenger_id),
    CONSTRAINT fk_travel_passes_passenger FOREIGN KEY (passenger_id) REFERENCES passengers (id),
    CONSTRAINT chk_travel_passes_balance_nonnegative CHECK (balance >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Audit trail of every balance change; amount sign convention lives in tx_type.
CREATE TABLE IF NOT EXISTS pass_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pass_id BIGINT NOT NULL,
    tx_type VARCHAR(20) NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    balance_after DECIMAL(10,2) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_pass_transactions_pass_id (pass_id),
    CONSTRAINT fk_pass_transactions_pass FOREIGN KEY (pass_id) REFERENCES travel_passes (id),
    CONSTRAINT chk_pass_transactions_balance_after_nonnegative CHECK (balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS routes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    route_name VARCHAR(120) NOT NULL,
    start_point VARCHAR(120) NOT NULL,
    end_point VARCHAR(120) NOT NULL,
    distance_km DECIMAL(8,2) NOT NULL,
    base_fare DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_routes_distance_positive CHECK (distance_km > 0),
    CONSTRAINT chk_routes_base_fare_positive CHECK (base_fare > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Stops belong to their route: CASCADE here avoids orphan stop rows when a route is removed.
CREATE TABLE IF NOT EXISTS route_stops (
    id BIGINT NOT NULL AUTO_INCREMENT,
    route_id BIGINT NOT NULL,
    stop_name VARCHAR(120) NOT NULL,
    sequence_no INT NOT NULL,
    offset_minutes INT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_route_stops_route_sequence (route_id, sequence_no),
    KEY idx_route_stops_route_id (route_id),
    CONSTRAINT fk_route_stops_route FOREIGN KEY (route_id) REFERENCES routes (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Single table for Bus and ElectricBus: subtype columns stay NULL for the other subtype.
CREATE TABLE IF NOT EXISTS vehicles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    vehicle_type VARCHAR(20) NOT NULL,
    vehicle_name VARCHAR(120) NOT NULL,
    capacity INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    last_location VARCHAR(120) NULL,
    current_route_id BIGINT NULL,
    bus_number VARCHAR(50) NULL,
    fuel_type VARCHAR(50) NULL,
    battery_level INT NULL,
    charging_station VARCHAR(120) NULL,
    PRIMARY KEY (id),
    KEY idx_vehicles_current_route_id (current_route_id),
    CONSTRAINT fk_vehicles_current_route FOREIGN KEY (current_route_id) REFERENCES routes (id) ON DELETE SET NULL,
    CONSTRAINT chk_vehicles_capacity_positive CHECK (capacity > 0),
    CONSTRAINT chk_vehicles_battery_range CHECK (battery_level IS NULL OR (battery_level >= 0 AND battery_level <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS schedules (
    id BIGINT NOT NULL AUTO_INCREMENT,
    route_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    departure_time TIME NOT NULL,
    day_type VARCHAR(20) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_schedules_route_id (route_id),
    KEY idx_schedules_vehicle_id (vehicle_id),
    KEY idx_schedules_route_departure (route_id, departure_time),
    CONSTRAINT fk_schedules_route FOREIGN KEY (route_id) REFERENCES routes (id),
    CONSTRAINT fk_schedules_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS trip_records (
    id BIGINT NOT NULL AUTO_INCREMENT,
    passenger_id BIGINT NOT NULL,
    pass_id BIGINT NOT NULL,
    route_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    schedule_id BIGINT NULL,
    fare DECIMAL(10,2) NOT NULL,
    boarded_at DATETIME NOT NULL,
    voided TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_trip_records_passenger_id (passenger_id),
    KEY idx_trip_records_pass_id (pass_id),
    KEY idx_trip_records_route_id (route_id),
    KEY idx_trip_records_vehicle_id (vehicle_id),
    KEY idx_trip_records_schedule_id (schedule_id),
    KEY idx_trip_records_boarded_at (boarded_at),
    KEY idx_trip_records_vehicle_schedule_boarded (vehicle_id, schedule_id, boarded_at),
    CONSTRAINT fk_trip_records_passenger FOREIGN KEY (passenger_id) REFERENCES passengers (id),
    CONSTRAINT fk_trip_records_pass FOREIGN KEY (pass_id) REFERENCES travel_passes (id),
    CONSTRAINT fk_trip_records_route FOREIGN KEY (route_id) REFERENCES routes (id),
    CONSTRAINT fk_trip_records_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id),
    CONSTRAINT fk_trip_records_schedule FOREIGN KEY (schedule_id) REFERENCES schedules (id),
    CONSTRAINT chk_trip_records_fare_positive CHECK (fare > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Operations feeds (student approvals, service alerts, stop details). Statements stay flat, no semicolons in comments.
CREATE TABLE IF NOT EXISTS student_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(120) NOT NULL,
    student_id VARCHAR(40) NOT NULL,
    institution VARCHAR(120) NOT NULL,
    email VARCHAR(190) NOT NULL,
    submitted_at DATETIME NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    PRIMARY KEY (id),
    KEY idx_student_requests_status (status),
    KEY idx_student_requests_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS service_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    alert_type VARCHAR(20) NOT NULL,
    route_label VARCHAR(120) NOT NULL,
    message VARCHAR(400) NOT NULL,
    show_until VARCHAR(60) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS stop_info (
    stop_name VARCHAR(120) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    distance_m INT NOT NULL,
    walk_min INT NOT NULL,
    issue_badge VARCHAR(40) NULL,
    issue_note VARCHAR(200) NULL,
    PRIMARY KEY (stop_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

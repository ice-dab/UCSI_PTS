# Architecture — JAVA-PTS-APP-01


## Layers and dependency rule

    ui
      -> core.service (the only surface the UI may call)
        -> infrastructure.dao (PreparedStatement only)
          -> infrastructure.db (Database, DaoBase, SchemaInstaller)
    core.model depends on nothing.
    ui must not import dao or java.sql. service must not import javax.swing.
    config + security are consumed by service/infrastructure, never by model.

Packages:

- `config.AppConfig` — PTS_DB_URL / PTS_DB_USER / PTS_DB_PASSWORD env win
  over ./db.properties; password has no default.
- `security.PasswordHasher` — PBKDF2WithHmacSHA256, 210000 iterations,
  16-byte SecureRandom salt, stored `pbkdf2$iter$salt$hash`, login throttle
  (5 failures -> 60s lock, in memory, Clock-injectable for tests),
  `security.Session` holds the logged-in Account + Passenger.
- `infrastructure.db.Database` — DriverManager connection per operation, no pool.
- `infrastructure.db.DaoBase` — bind/map helpers, BIGINT<->String id crossing,
  SQLException -> AppException translation.
- `infrastructure.dao.*Dao` — Account, Passenger, TravelPass, PassTransaction,
  Route (+stops), Vehicle, Schedule, TripRecord.
- `core.service.*` — AuthService (M0), PassService (M1), RouteScheduleService (M2),
  TripService (M3), AdminService (M4), OperationsService (student requests, alerts,
  nearest stops, dashboard figures), DemoData (first-start network), AppContext.
- `shared` — AppException, ConfigException, ValidationException, Money, Validator.

## Course requirements -> classes

| Requirement | Classes |
|---|---|
| At least 6 connected classes | Passenger -> TravelPass -> PassTransaction; Route -> RouteStop -> Schedule -> TripRecord -> Passenger; Schedule -> TransportVehicle (Bus/ElectricBus); Account -> Passenger |
| At least 2 inheritance | TransportVehicle -> Bus, TransportVehicle -> ElectricBus; Passenger -> StudentPassenger |
| At least 1 abstract class | TransportVehicle (abstract getVehicleType) |
| At least 1 interface | Trackable (getLocation/getStatus), implemented by TransportVehicle |
| Polymorphism site 1 | List<TransportVehicle> calls getVehicleType()/getStatus()/getLocation() (ElectricBus appends battery to status) |
| Polymorphism site 2 | TripRecord.calculateFare() and TripService.calculateFare() use passenger.getDiscountRate() (StudentPassenger overrides with 0.20) |
| Polymorphism site 3 | List<Trackable> tracking board (vehicles by location/status) |
| Encapsulation | private fields + getters/setters in core.model (no public mutable fields) |
| CRUD | AdminService over Route/Vehicle/Schedule/Passenger DAOs |
| Real DB operations | all DAOs use PreparedStatement against MySQL |

Student discount: single constant `PassengerDao.STUDENT_DISCOUNT_RATE = 0.20`.
PassengerDao grants it only when the latest `student_requests` row of the
student is APPROVED, so the rate is derived, never stored.

## ER diagram (text, 12 tables)

    accounts(id PK, email UNIQUE, password_hash, role, created_at)
      <- passengers(account_id FK UNIQUE, passenger_type, full_name, phone,
                    student_id UNIQUE NULL, university, created_at)
    passengers(id PK)
      <- travel_passes(passenger_id FK UNIQUE, pass_type, balance, expiry_date)
      <- trip_records(passenger_id FK, pass_id FK, route_id FK, vehicle_id FK,
                      schedule_id FK NULL, fare, boarded_at, voided)
    travel_passes(id PK) <- pass_transactions(pass_id FK, tx_type, amount, balance_after)
    routes(id PK, route_name, start_point, end_point, distance_km, base_fare)
      <- route_stops(route_id FK CASCADE, stop_name, sequence_no, offset_minutes,
                     UNIQUE(route_id, sequence_no))
      <- schedules(route_id FK, vehicle_id FK, departure_time, day_type)
      <- vehicles.current_route_id FK SET NULL
    vehicles(id PK, vehicle_type BUS/ELECTRIC_BUS, vehicle_name, capacity,
             status, last_location, bus_number, fuel_type,
             battery_level, charging_station)

Three more tables stand alone: `student_requests` (full_name, student_id,
institution, email, submitted_at, status PENDING/APPROVED/REJECTED),
`service_alerts` and `stop_info`. `student_requests` matches a passenger
through `student_id`.

Model mapping notes: model ids are String, columns BIGINT AUTO_INCREMENT;
vehicle_type BUS/ELECTRIC_BUS maps to model "Bus"/"ElectricBus";
passenger email is read through a JOIN with accounts; RouteStop carries no id.

## Transaction flow

recordTrip (TripService) — single JDBC transaction:

    BEGIN
    SELECT ... FROM travel_passes WHERE passenger_id = ? FOR UPDATE
    check expiry_date >= trip date
    fare = route.base_fare * (1 - passenger.discountRate)
    check balance >= fare
    check COUNT(non-voided trips vehicle+schedule+date) < vehicle.capacity
    UPDATE travel_passes balance
    INSERT trip_records + pass_transactions(FARE)
    COMMIT

voidTrip mirrors it: lock pass, mark trip voided, UPDATE balance, INSERT REFUND,
COMMIT. buyPass/topUp follow the same pattern (PURCHASE/TOPUP transactions).
If any step fails the whole transaction rolls back; balance can never go negative
because the pass row is locked before the check.

## Schema installer

SchemaInstaller reads db/schema.sql from the classpath (`/db/schema.sql`,
copied to src/main/resources/db/schema.sql at build time) and falls back to
./db/schema.sql in the working directory. Statements are split on ';'
outside quotes/comments and executed one by one. No Flyway.

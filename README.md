# PTS_UCSI - Public Transportation Pass and Route Management System

A Java 21 desktop application for a campus bus service. Passengers and students buy or top up a travel pass and record trips. An administrator manages routes, vehicles and schedules, and approves student discount requests. Everything on screen comes from MySQL.

- Interface: Swing with the FlatLaf look and feel
- Data: MySQL through plain JDBC, no ORM and no web framework
- Report: [docs/PTS_UCSI_Report.pdf](docs/PTS_UCSI_Report.pdf) (Word version: [docs/PTS_UCSI_Report.docx](docs/PTS_UCSI_Report.docx))

## What it does

| Role | Can do |
|---|---|
| Passenger | Sign up, buy a pass (daily, weekly, monthly), top up, browse routes and stops, record trips, read history and receipts |
| Student | Everything a passenger does, plus a Verify button. After an administrator approves, the student pass opens by itself and every fare is 20% lower |
| Administrator | Dashboard, fleet, passengers, student approvals, routes, schedules, trips, tracking, service alerts |

Sign-up asks for a name, a password and an account type. The name is also the login name. After sign-up the user enters the application directly.

The first start loads one administrator and a small network: 5 routes, 11 vehicles (UB buses on the UCSI route, MRT buses on rail routes, GOKL electric buses on the others) and 33 schedules. There are no sample passengers. Schedules are examples, not a real timetable. Payments are simulated: a purchase or a top-up writes a transaction row and contacts no payment gateway.

## Quick start

You need Java 21, Maven 3.9 or newer, and a running MySQL server.

1. Create the database and the application user. Open `db/setup.sql`, replace `<GANTI_PASSWORD>` with a password you choose, then run:

   ```bash
   mysql -uroot -p < db/setup.sql
   ```

2. Tell the application how to connect:

   ```bash
   cp db.properties.example db.properties
   ```

   Put the same password in `db.properties`. Environment variables `PTS_DB_URL`, `PTS_DB_USER` and `PTS_DB_PASSWORD` override the file. The password has no default, and the program stops with a clear message if it is empty.

3. Build and run:

   ```bash
   ./mvnw package -DskipTests
   java -jar target/pts.jar
   ```

The application creates its tables on first start from `db/schema.sql`.

Sign in as `admin` with the password `Admin1234`. Use **Sign up** on the login page to create passengers and students.

Other commands:

```bash
java -jar target/pts.jar --smoke   # headless check, prints UI-SMOKE-OK
./mvnw test                        # run the tests
```

Run from IntelliJ IDEA or VS Code by opening the folder as a Maven project and running `org.ucsiUni.Main`.

### Try the student discount

1. Sign up as a passenger, then log out and sign up as a student.
2. As the student, open **Verification** and press **Verify**.
3. Log in as `admin`, open **Student approvals** and press **Approve**.
4. Log in as the student again. The pass is open. Top up, then record a trip on the UCSI route: the fare is RM 2.00 instead of RM 2.50.

## Tests

`./mvnw test` runs 66 tests. 11 of them need a separate empty database named `pts_test` and are skipped without it. The suite covers the domain model, password hashing, login lockout, the full sign-up to discounted-trip flow against MySQL, two trips racing for one balance, and the layering rules (the UI imports no DAO and no `java.sql`).

## Project layout

```
src/main/java/org/ucsiUni/
  config/               AppConfig (environment variables or db.properties)
  security/             PasswordHasher (PBKDF2), LoginThrottle, Session
  core/model/           Domain classes, no JDBC and no Swing
  core/service/         Auth, Pass, Trip, Route and schedule, Admin, Operations services
  infrastructure/db/    Database, DaoBase, SchemaInstaller
  infrastructure/dao/   One PreparedStatement DAO per table
  shared/               AppException and subclasses, Money, Validator
  ui/                   Screens, reusable components, Theme
db/                     setup.sql (database and user), schema.sql (tables)
docs/                   Report, architecture notes, figures
```

Each layer calls only the layer below it: UI, services, DAOs, database. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) explains the rules, the tables and the trip transaction.

## Credits

The class model (TransportVehicle, Bus, ElectricBus, Passenger, StudentPassenger, TravelPass, PassType, Route) started from the object-oriented design stage written by Faiz Hafidz Muhammad Prananto. The GUI, the database, the services and the tests build on it. Section 3.3 of the report shows how the two stages fit together.

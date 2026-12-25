# Railway Management System

Console-based railway reservation system built with **Core Java 17**, **Microsoft SQL Server** and **plain JDBC** (no frameworks).

- **Admins** maintain trains, classes, seats, stations, routes, schedules, fare rules and cancellation rules. They also prepare charts, view bookings and occupancy, and read reports and the audit log.
- **Passengers** search trains between any two stops, check segment-wise seat availability, and book 1–6 travellers per PNR (with a waiting list). They can also check PNR status, cancel all or some travellers with tiered refunds, and manage their profile.

## Highlights

- **Per-hop seat model.** A seat is reserved one route hop at a time, so the same berth can be sold NDLS→AGC and AGC→BPL. A `UNIQUE(ScheduleId, SeatId, HopSequence)` constraint makes double-booking impossible, even under concurrency.
- **Concurrency-safe booking.**
  - Each booking runs in a single transaction. A seat lost to another booking makes the allocator retry the next seat, and the transaction is retried if SQL Server reports a deadlock.
  - An application lock serializes waiting-list numbering.
  - This is proven by an 8-thread JUnit test.
- **Waiting list.**
  - Numbers stay consecutive (gaps close).
  - Promotion is segment-aware and runs in priority order.
  - There is a limit per class, and a booking that would overflow it is rejected whole.
  - Prepare Chart cancels the remaining waiting list with full refunds.
- **Clean Code.** Small single-purpose classes and methods, constructor injection, Java records with `Optional` instead of null, and an exception hierarchy instead of error codes. No credentials appear in code.

## Documentation

| Document | Contents |
|---|---|
| [docs/ER_DIAGRAM.md](docs/ER_DIAGRAM.md) | ER diagram, relationships, key design decisions |
| [docs/PROJECT_PLAN.md](docs/PROJECT_PLAN.md) | 5-step delivery plan and what each step delivered |
| [database/schema.sql](database/schema.sql) | Full SQL Server DDL (15 tables) |
| [database/seed.sql](database/seed.sql) | Fare rules, cancellation tiers, sample train with 7 upcoming runs |
| [database/create_app_login.sql](database/create_app_login.sql) | Least-privilege SQL login for the application |

## Folder structure

```
├── config/config.properties.example  # copy to config.properties (git-ignored)
├── database/                         # schema.sql, seed.sql, create_app_login.sql
├── docs/                             # ER diagram, project plan
└── src/
    ├── main/java/com/railway/
    │   ├── Main.java                 # entry point: config → connection → application
    │   ├── RailwayApplication.java   # schema check, housekeeping, start screen
    │   ├── ServiceRegistry.java      # wires every DAO and service (composition root)
    │   ├── config/                   # AppConfig: config file + environment variables
    │   ├── db/                       # ConnectionProvider, TransactionManager, SQL error codes
    │   ├── model/ (+ enums/)         # immutable records and enums
    │   ├── dao/                      # JDBC data access (PreparedStatement only)
    │   ├── service/                  # business rules and transaction boundaries
    │   │   ├── security/             # PBKDF2 password hashing
    │   │   └── validation/           # input validation rules
    │   ├── ui/                       # console I/O, menus, prompts, tables
    │   │   ├── passenger/            # passenger screens
    │   │   └── admin/                # admin screens
    │   └── exception/                # RailwayException hierarchy
    └── test/java/com/railway/        # unit tests + DB integration tests
```

## Quick start

**Prerequisites:** JDK 17+, Maven 3.8+, SQL Server 2019+ with `sqlcmd`, TCP/IP enabled on port 1433 and mixed-mode authentication turned on.

```powershell
# 1. Database (schema.sql drops and recreates RailwayDB)
sqlcmd -S localhost -E -i database/schema.sql
sqlcmd -S localhost -E -i database/seed.sql
sqlcmd -S localhost -E -i database/create_app_login.sql -v AppPassword="<choose a strong password>"

# 2. Configuration: copy, then set db.password to the password chosen above
copy config\config.properties.example config\config.properties

# 3. Build, test, run (run from the repository root)
mvn package
java -jar target/railway-management-system.jar
```

On the first start the application asks you to create the administrator account.

Every setting can also come from environment variables (`RAILWAY_DB_URL`, `RAILWAY_DB_USER`, `RAILWAY_DB_PASSWORD`). Another config file can be selected with `-Drailway.config=<path>`.

## Tests

`mvn test` runs the unit tests. When `config/config.properties` points at a database with the schema loaded, it also runs the integration tests (concurrent booking, waiting-list lifecycle, Prepare Chart, cancellation tiers). Integration tests create their own train and data, and remove them afterwards. Without a database they are skipped.

## Progress

- [x] **Step 1**: Design (ER diagram, schema) and project setup
- [x] **Step 2**: Users, login and railway data management
- [x] **Step 3**: Train search and seat availability
- [x] **Step 4**: Booking, cancellation and waiting list
- [x] **Step 5**: Reports, audit and concurrency testing

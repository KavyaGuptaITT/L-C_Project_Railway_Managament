# Railway Management System

Console-based railway reservation system built with **Core Java**, **Microsoft SQL Server** and **JDBC** (no frameworks).

Admins maintain trains, stations, routes, classes and schedules. Passengers search trains, check segment-wise seat availability, book tickets for 1–6 travellers (with waiting list), check PNR status and cancel with refunds.

## Documentation

| Document | Contents |
|---|---|
| [docs/ER_DIAGRAM.md](docs/ER_DIAGRAM.md) | ER diagram, relationships, key design decisions |
| [docs/PROJECT_PLAN.md](docs/PROJECT_PLAN.md) | 5-step delivery plan and Step 1 checklist |
| [database/schema.sql](database/schema.sql) | Full SQL Server DDL (15 tables) |
| [database/seed.sql](database/seed.sql) | Reference and sample data |

## Folder structure

```
railway-management-system/
├── config/
│   └── config.properties.example   # copy to config.properties (git-ignored)
├── database/
│   ├── schema.sql                  # creates RailwayDB + all tables
│   └── seed.sql                    # fare rules, cancellation tiers, sample train
├── docs/
│   ├── ER_DIAGRAM.md
│   └── PROJECT_PLAN.md
├── src/
│   ├── main/java/com/railway/
│   │   ├── Main.java               # entry point
│   │   ├── config/                 # AppConfig - reads config.properties / env vars
│   │   ├── model/                  # entity POJOs
│   │   │   └── enums/              # Role, BookingStatus, PassengerStatus, ...
│   │   ├── dao/                    # JDBC data access (PreparedStatement)
│   │   ├── service/                # business rules + transaction boundaries
│   │   ├── ui/                     # console menus and input handling
│   │   ├── exception/              # RailwayException hierarchy
│   │   └── util/                   # DBConnection
│   └── test/java/com/railway/      # JUnit 5 tests (concurrency test in Step 5)
├── pom.xml
└── README.md
```

## Setup

**Prerequisites:** JDK 17+, Maven 3.8+, SQL Server 2019+ (with `sqlcmd`).

1. **Create the database**
   ```bash
   sqlcmd -S localhost -E -i database/schema.sql
   sqlcmd -S localhost -E -i database/seed.sql
   ```
   `schema.sql` drops and recreates `RailwayDB`, so it is safe to re-run during development.

2. **Configure the connection**
   ```bash
   cp config/config.properties.example config/config.properties
   ```
   Edit `db.url`, `db.user`, `db.password` – or set `RAILWAY_DB_URL`, `RAILWAY_DB_USER`, `RAILWAY_DB_PASSWORD`.
   Make sure SQL Server has TCP/IP enabled on port 1433 and SQL authentication turned on if you use a SQL login.

3. **Build and run**
   ```bash
   mvn compile exec:java
   ```
   Expected output:
   ```
   Connected to : Microsoft SQL Server 17.00.xxxx
   Database     : RailwayDB
   Tables found : 15 (expected 15)
   ```

## Progress

- [x] **Step 1** – Design (ER diagram, schema) & project setup
- [ ] Step 2 – Users, login & railway data management
- [ ] Step 3 – Train search & seat availability
- [ ] Step 4 – Booking, cancellation & waiting list
- [ ] Step 5 – Reports, audit & concurrency testing

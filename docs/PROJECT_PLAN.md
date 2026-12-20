# Project Plan – 5 Steps

The problem statement lists 9 development phases. They are grouped into 5 deliverable steps, each delivered as its own pull request.

| Step | Covers phases | Scope | Status |
|---|---|---|---|
| **1. Design & Project Setup** | 1, 2 | Requirements, ER diagram, SQL Server schema + seed data, Maven project, layered package structure, config loading, JDBC connection check | ✅ This PR |
| **2. Users & Railway Data** | 3, 4 | Registration, login with PBKDF2, first-run admin setup, role menus; admin CRUD for trains, classes, seats, stations, routes, schedules, fare & cancellation rules (soft delete) | ⏳ Next |
| **3. Search & Availability** | 5 | Route-based search (source before destination, DayOffset date conversion), segment-wise seat availability, fare calculation | ⏳ |
| **4. Booking, Cancellation & Waiting List** | 6, 7 | Multi-passenger booking (1–6), per-hop seat allocation in one transaction with retry, PNR generation, WL, cancellation tiers, refunds, segment-aware WL promotion, Prepare Chart | ⏳ |
| **5. Reports, Audit & Testing** | 8, 9 | Booking/occupancy reports, audit log, input validation hardening, automated concurrent-booking test (JUnit 5 + ExecutorService/CountDownLatch); optional RAC/Tatkal/delay simulation | ⏳ |

## Step 1 – Deliverables checklist

- [x] Entities, attributes and relationships finalized → [`ER_DIAGRAM.md`](ER_DIAGRAM.md)
- [x] Per-hop seat occupancy model (`SeatReservations` + `UNIQUE(ScheduleId, SeatId, HopSequence)`)
- [x] Stop timings in `TrainRoutes` (`ArrivalTime`, `DepartureTime`, `DayOffset`); `TrainSchedules` holds only origin date
- [x] Waiting-list structure (`BookingPassengers.Status`, `WaitlistNumber`, `TravelClasses.WaitlistLimit`)
- [x] `database/schema.sql` – 15 tables, PK/FK/UNIQUE/CHECK constraints, indexes
- [x] `database/seed.sql` – fare rules, cancellation tiers, stations, sample train with route/seats/schedules
- [x] Maven project (`pom.xml`) – only dependency is `mssql-jdbc` (+ JUnit for tests)
- [x] Layered packages: `ui → service → dao → SQL Server`
- [x] `AppConfig` – DB settings from `config/config.properties` or environment variables (never hardcoded)
- [x] `DBConnection` – JDBC connection factory + rollback helper
- [x] `Main` – startup connection check

## Layered architecture

```mermaid
flowchart TD
    UI["ui – Console menus & input"] --> SVC["service – Business rules & transactions"]
    SVC --> DAO["dao – SQL via PreparedStatement"]
    DAO --> DB[("SQL Server – RailwayDB")]
    SVC -. "one Connection per unit of work<br/>setAutoCommit(false) / commit / rollback" .-> DAO
    CFG["config – AppConfig"] --> UTIL["util – DBConnection"]
    UTIL --> DAO
```

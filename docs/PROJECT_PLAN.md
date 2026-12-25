# Project Plan – 5 Steps

The problem statement lists 9 development phases. They are grouped into 5 deliverable steps. All five steps are complete.

| Step | Covers phases | Scope | Status |
|---|---|---|---|
| **1. Design & Project Setup** | 1, 2 | Requirements, ER diagram, SQL Server schema + seed data, Maven project, layered package structure, config loading, JDBC connection check | ✅ Done |
| **2. Users & Railway Data** | 3, 4 | Registration, login with PBKDF2, first-run admin setup, role menus; admin management of trains, classes, seats, stations, routes, schedules, fare & cancellation rules (soft delete) | ✅ Done |
| **3. Search & Availability** | 5 | Route-based search (source before destination, DayOffset date conversion), segment-wise seat availability, fare calculation | ✅ Done |
| **4. Booking, Cancellation & Waiting List** | 6, 7 | Multi-traveller booking (1–6), per-hop seat allocation in one transaction with retry, PNR generation, waiting list, cancellation tiers, refunds, segment-aware promotion, Prepare Chart | ✅ Done |
| **5. Reports, Audit & Testing** | 8, 9 | Booking/occupancy reports, audit log, input validation, automated concurrent-booking test (JUnit 5 + ExecutorService/CountDownLatch) | ✅ Done |

## Step 1 – Deliverables

- [x] Entities, attributes and relationships finalized → [`ER_DIAGRAM.md`](ER_DIAGRAM.md)
- [x] Per-hop seat occupancy model (`SeatReservations` + `UNIQUE(ScheduleId, SeatId, HopSequence)`)
- [x] Stop timings in `TrainRoutes` (`ArrivalTime`, `DepartureTime`, `DayOffset`); `TrainSchedules` holds only the origin date
- [x] Waiting-list structure (`BookingPassengers.Status`, `WaitlistNumber`, `TravelClasses.WaitlistLimit`)
- [x] `database/schema.sql`: 15 tables, PK/FK/UNIQUE/CHECK constraints, indexes
- [x] `database/seed.sql`: fare rules, cancellation tiers, stations, sample train with route/seats/schedules
- [x] Maven project (`pom.xml`): the only runtime dependency is `mssql-jdbc` (plus JUnit for tests)
- [x] Layered packages: `ui → service → dao → SQL Server`
- [x] `AppConfig`: DB settings from `config/config.properties` or environment variables (never hardcoded)
- [x] JDBC connection handling (now the `db` package: `ConnectionProvider` + `TransactionManager`)

## Steps 2–5 – What was delivered

**Step 2: Users and railway data**
- `AuthService`: first-run admin, registration, login with a generic error message, change password. Passwords use PBKDF2-SHA256 with 210k iterations and a salt.
- `ProfileService`: passengers view and update their own details.
- Admin services: `TrainService`, `StationService`, `RouteService`, `ScheduleService`, `PricingRulesService`.
  - A route is frozen once bookings exist, distances and times must increase, and a halt cannot cross midnight.
  - Runs can be added over a date range, with departed dates and duplicates skipped.
  - Cancellation tiers must not overlap.
  - Trains and stations are soft-deleted.

**Step 3: Search and availability**
- `TrainSearchService`: route-based search where the source must come before the destination. `DayOffset` converts the journey date into the run's origin date.
- Segment-wise free seats per class, waiting-list status, and the fare per traveller (`FareCalculator`).

**Step 4: Booking, cancellation and waiting list**
- `BookingService`: 1–6 travellers, per-hop seat allocation in one transaction, the next seat tried if one is lost, deadlock retry, a unique 10-digit PNR, and waiting-list overflow rejected whole.
- `CancellationService`: cancel the whole booking or chosen travellers. Charges follow the tier for the hours left; waiting-list travellers get a full refund; cancelling after departure is blocked.
- `WaitlistManager`: segment-aware promotion in priority order, with gaps closed so numbers stay consecutive.
- `ChartService`: Prepare Chart closes the run and refunds the remaining waiting list in full.

**Step 5: Reports, audit and testing**
- `ReportService`: booking summary for a date range (revenue, refunds, charges kept) and occupancy per run.
- `AuditService`: every state change is logged with who did it and when.
- `InputValidator`: central validation rules.
- 69 unit tests, plus DB integration tests: an 8-thread single-seat race, seat reuse on non-overlapping segments, and the waiting-list lifecycle.

## Layered architecture

```mermaid
flowchart TD
    UI["ui – Console menus & input"] --> SVC["service – Business rules & transactions"]
    SVC --> DAO["dao – SQL via PreparedStatement"]
    DAO --> DB[("SQL Server – RailwayDB")]
    SVC -. "one Connection per unit of work<br/>commit / rollback / deadlock retry" .-> DAO
    CFG["config – AppConfig"] --> DBP["db – ConnectionProvider + TransactionManager"]
    DBP --> SVC
```

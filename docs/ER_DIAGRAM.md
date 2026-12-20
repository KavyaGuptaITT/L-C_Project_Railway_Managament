# ER Diagram – Railway Management System

Database: **Microsoft SQL Server** (`RailwayDB`) · 15 tables · DDL in [`database/schema.sql`](../database/schema.sql)

## 1. Full Entity-Relationship Diagram

```mermaid
erDiagram
    Users ||--o| Passengers : "has profile"
    Users ||--o{ Bookings : "makes"
    Users |o--o{ AuditLogs : "performs"

    Trains ||--|{ TrainRoutes : "runs via"
    Stations ||--o{ TrainRoutes : "is stop in"
    Trains ||--o{ TravelClasses : "offers"
    FareRules ||--o{ TravelClasses : "prices"
    TravelClasses ||--|{ Seats : "contains"
    Trains ||--o{ TrainSchedules : "runs on"

    TrainSchedules ||--o{ Bookings : "booked on"
    TravelClasses ||--o{ Bookings : "class of"
    Stations ||--o{ Bookings : "source / destination"

    Bookings ||--|{ BookingPassengers : "contains 1..6"
    Seats |o--o{ BookingPassengers : "assigned to"
    BookingPassengers ||--o{ SeatReservations : "holds per hop"
    Seats ||--o{ SeatReservations : "reserved as"
    TrainSchedules ||--o{ SeatReservations : "for run"

    Bookings ||--|{ PaymentTransactions : "paid / refunded"
    BookingPassengers |o--o{ PaymentTransactions : "refund for"

    Users {
        int UserId PK
        varchar LoginId UK
        varchar PasswordHash "PBKDF2WithHmacSHA256"
        varchar Salt "random per user"
        varchar Role "ADMIN | PASSENGER"
        bit IsActive
        datetime2 CreatedAt
    }
    Passengers {
        int PassengerId PK
        int UserId FK,UK "1:1 with Users"
        nvarchar FullName
        varchar Email UK
        varchar Phone
        date DateOfBirth
        char Gender "M | F | O"
    }
    Stations {
        int StationId PK
        varchar StationCode UK
        nvarchar StationName
        nvarchar City
        nvarchar State
        bit IsActive
    }
    Trains {
        int TrainId PK
        varchar TrainNumber UK
        nvarchar TrainName
        varchar TrainType
        bit IsActive "soft delete"
        datetime2 CreatedAt
    }
    TrainRoutes {
        int RouteId PK
        int TrainId FK
        int StationId FK
        int StopSequence "UK with TrainId"
        int DistanceFromOriginKm
        time ArrivalTime
        time DepartureTime
        int DayOffset "0 = origin day"
        bit IsActive
    }
    FareRules {
        int FareRuleId PK
        varchar ClassCode UK "SL, 3A, 2A, 1A, CC"
        nvarchar ClassName
        decimal RatePerKm "10,2"
        decimal ReservationCharge "10,2"
        decimal TaxPercent "5,2"
        bit IsActive
    }
    TravelClasses {
        int TravelClassId PK
        int TrainId FK
        varchar ClassCode FK "UK with TrainId"
        int WaitlistLimit "default 10"
        bit IsActive
    }
    Seats {
        int SeatId PK
        int TravelClassId FK
        varchar CoachNumber
        int SeatNumber
        varchar BerthType
        bit IsActive
    }
    TrainSchedules {
        int ScheduleId PK
        int TrainId FK
        date OriginDepartureDate "UK with TrainId"
        varchar Status "OPEN | CHART_PREPARED | DEPARTED | CANCELLED"
        bit IsActive
    }
    CancellationRules {
        int CancellationRuleId PK
        int MinHoursBefore
        int MaxHoursBefore "NULL = no upper bound"
        decimal ChargePercent "5,2"
        bit IsActive
    }
    Bookings {
        int BookingId PK
        char PNR UK "10 random digits"
        int UserId FK
        int ScheduleId FK
        int TravelClassId FK
        int SourceStationId FK
        int DestinationStationId FK
        date JourneyDate "at boarding station"
        datetime2 BookingDate
        decimal TotalFare "10,2"
        varchar Status "WAITLISTED | CONFIRMED | PARTIALLY_CANCELLED | CANCELLED"
    }
    BookingPassengers {
        int BookingPassengerId PK
        int BookingId FK
        nvarchar Name
        int Age
        char Gender
        varchar Status "CONFIRMED | WAITLISTED | CANCELLED"
        int WaitlistNumber "WL n, NULL unless WAITLISTED"
        int SeatId FK "NULL unless CONFIRMED"
        decimal Fare "10,2"
        datetime2 CancelledAt
    }
    SeatReservations {
        int SeatReservationId PK
        int ScheduleId FK "UK(ScheduleId, SeatId, HopSequence)"
        int SeatId FK
        int HopSequence "hop n = stop n to n+1"
        int BookingPassengerId FK
    }
    PaymentTransactions {
        int TransactionId PK
        int BookingId FK
        int BookingPassengerId FK "NULL for full-PNR payment"
        varchar Type "PAYMENT | REFUND"
        decimal Amount "10,2"
        decimal CancellationCharge "10,2"
        datetime2 TransactionDate
        nvarchar Remarks
    }
    AuditLogs {
        bigint AuditId PK
        int UserId FK "NULL = system"
        varchar Action
        varchar EntityName
        varchar EntityId
        nvarchar Details
        datetime2 CreatedAt
    }
```

> `CancellationRules` is a stand-alone configuration table (no foreign keys); the service layer reads the active tiers when it calculates a refund.

## 2. Domain view (simplified)

```mermaid
flowchart LR
    subgraph Railway_Data["Railway data (Admin)"]
        T[Trains] --> R[TrainRoutes]
        S[Stations] --> R
        T --> TC[TravelClasses] --> SE[Seats]
        FR[FareRules] --> TC
        T --> SC[TrainSchedules]
        CR[CancellationRules]
    end
    subgraph Users_Data["Users"]
        U[Users] --> P[Passengers]
    end
    subgraph Booking_Data["Booking (Passenger)"]
        B[Bookings] --> BP[BookingPassengers] --> SR[SeatReservations]
        B --> PT[PaymentTransactions]
    end
    U --> B
    SC --> B
    TC --> B
    SE --> SR
    SC --> SR
    U -.-> AL[AuditLogs]
```

## 3. Relationship summary

| Relationship | Cardinality | Enforced by |
|---|---|---|
| Users – Passengers | 1 : 0..1 | `UQ_Passengers_UserId` + FK (admins have no profile) |
| Users – Bookings | 1 : N | `FK_Bookings_Users` |
| Trains – TrainRoutes – Stations | M : N via TrainRoutes | `UQ(TrainId, StopSequence)`, `UQ(TrainId, StationId)` |
| Trains – TravelClasses | 1 : N | `UQ(TrainId, ClassCode)` |
| FareRules – TravelClasses | 1 : N on `ClassCode` | `FK_TravelClasses_FareRules` – a class can't exist without a fare rule |
| TravelClasses – Seats | 1 : N | `UQ(TravelClassId, CoachNumber, SeatNumber)` |
| Trains – TrainSchedules | 1 : N | `UQ(TrainId, OriginDepartureDate)` – one run per day |
| Bookings – BookingPassengers | 1 : 1..6 | FK; the 1..6 limit is validated in the service layer |
| BookingPassengers – SeatReservations | 1 : N (one row per hop) | `FK_SR_BookingPassengers` |
| Schedule + Seat + Hop | unique | **`UQ_SR_ScheduleSeatHop`** – prevents double booking |
| Bookings – PaymentTransactions | 1 : N | `FK_PT_Bookings` |

## 4. Key design decisions

### 4.1 Per-hop seat occupancy (prevents double booking)
A route with stops `1 → 2 → 3 → 4 → 5` has hops `1, 2, 3, 4` (hop *n* = stop *n* → *n+1*).
A traveller going from stop *a* to stop *b* reserves hops `a … b-1` on one seat:

| Traveller | Segment | Rows in SeatReservations (ScheduleId, SeatId, Hop) |
|---|---|---|
| A | Stop 1 → 3 | (7, 12, **1**), (7, 12, **2**) |
| B | Stop 3 → 5 | (7, 12, **3**), (7, 12, **4**) ✅ same seat reused, no overlap |
| C | Stop 2 → 4 | (7, 12, **2**) ❌ rejected by `UQ_SR_ScheduleSeatHop` |

Because the database enforces this, two concurrent JDBC transactions can never both win the same seat-hop. The loser gets SQL error **2627**, rolls back and retries with another seat, or goes to the waiting list.

**Seat availability** for a segment = seats of the class with **no** reservation row for any hop in `[a, b-1]`.

### 4.2 Stop timings live in TrainRoutes
`TrainSchedules` stores only `OriginDepartureDate`. Time at any station = `OriginDepartureDate + DayOffset` with `ArrivalTime`/`DepartureTime` from `TrainRoutes`.
When a passenger searches for date **D** from station **X**: `OriginDepartureDate = D − DayOffset(X)`.

### 4.3 Waiting list
- `BookingPassengers.Status = 'WAITLISTED'` with `WaitlistNumber` = WL position per *(Schedule, Class)*.
- A CHECK constraint guarantees: WAITLISTED ⇒ has WL number, no seat; CONFIRMED ⇒ has seat, no WL number.
- Limit per class is `TravelClasses.WaitlistLimit` (default 10).
- Promotion is segment-aware: lowest WL number whose *whole* segment is free gets the released seat.

### 4.4 Soft delete
`Trains`, `TrainRoutes`, `TravelClasses`, `Seats`, `TrainSchedules`, `Stations` have `IsActive`. Nothing that a booking refers to is ever hard-deleted; no `ON DELETE CASCADE` is used anywhere.

### 4.5 Money and security
- All money columns are `DECIMAL(10,2)`.
- Passwords: `PBKDF2WithHmacSHA256` hash + random per-user salt (both Base64). Plain text is never stored.
- PNR: `CHAR(10)`, digits only (CHECK) and `UNIQUE`; regenerated on collision.

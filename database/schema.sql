/* =====================================================================
   Railway Management System - Database Schema (Microsoft SQL Server)
   Step 1: Requirement & Design + Project Setup

   Run:  sqlcmd -S localhost -E -i database/schema.sql
   Re-runnable: drops and recreates the RailwayDB database.
   ===================================================================== */

USE master;
GO

IF DB_ID('RailwayDB') IS NOT NULL
BEGIN
    ALTER DATABASE RailwayDB SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE RailwayDB;
END
GO

CREATE DATABASE RailwayDB;
GO

USE RailwayDB;
GO

/* ---------------------------------------------------------------------
   1. USERS  - login credentials and role
   --------------------------------------------------------------------- */
CREATE TABLE Users (
    UserId        INT IDENTITY(1,1)  NOT NULL CONSTRAINT PK_Users PRIMARY KEY,
    LoginId       VARCHAR(50)        NOT NULL CONSTRAINT UQ_Users_LoginId UNIQUE,
    PasswordHash  VARCHAR(255)       NOT NULL,          -- Base64 PBKDF2WithHmacSHA256 hash
    Salt          VARCHAR(64)        NOT NULL,          -- Base64 random per-user salt
    Role          VARCHAR(20)        NOT NULL
                  CONSTRAINT CK_Users_Role CHECK (Role IN ('ADMIN', 'PASSENGER')),
    IsActive      BIT                NOT NULL CONSTRAINT DF_Users_IsActive DEFAULT 1,
    CreatedAt     DATETIME2          NOT NULL CONSTRAINT DF_Users_CreatedAt DEFAULT SYSDATETIME()
);
GO

/* ---------------------------------------------------------------------
   2. PASSENGERS - profile of a registered user (1 : 1 with Users)
   --------------------------------------------------------------------- */
CREATE TABLE Passengers (
    PassengerId   INT IDENTITY(1,1)  NOT NULL CONSTRAINT PK_Passengers PRIMARY KEY,
    UserId        INT                NOT NULL CONSTRAINT UQ_Passengers_UserId UNIQUE,
    FullName      NVARCHAR(100)      NOT NULL,
    Email         VARCHAR(100)       NOT NULL CONSTRAINT UQ_Passengers_Email UNIQUE,
    Phone         VARCHAR(15)        NOT NULL,
    DateOfBirth   DATE               NOT NULL,
    Gender        CHAR(1)            NOT NULL
                  CONSTRAINT CK_Passengers_Gender CHECK (Gender IN ('M', 'F', 'O')),
    CONSTRAINT FK_Passengers_Users FOREIGN KEY (UserId) REFERENCES Users(UserId)
);
GO

/* ---------------------------------------------------------------------
   3. STATIONS
   --------------------------------------------------------------------- */
CREATE TABLE Stations (
    StationId     INT IDENTITY(1,1)  NOT NULL CONSTRAINT PK_Stations PRIMARY KEY,
    StationCode   VARCHAR(10)        NOT NULL CONSTRAINT UQ_Stations_Code UNIQUE,
    StationName   NVARCHAR(100)      NOT NULL,
    City          NVARCHAR(50)       NOT NULL,
    State         NVARCHAR(50)       NOT NULL,
    IsActive      BIT                NOT NULL CONSTRAINT DF_Stations_IsActive DEFAULT 1
);
GO

/* ---------------------------------------------------------------------
   4. TRAINS  (soft delete via IsActive)
   --------------------------------------------------------------------- */
CREATE TABLE Trains (
    TrainId       INT IDENTITY(1,1)  NOT NULL CONSTRAINT PK_Trains PRIMARY KEY,
    TrainNumber   VARCHAR(10)        NOT NULL CONSTRAINT UQ_Trains_Number UNIQUE,
    TrainName     NVARCHAR(100)      NOT NULL,
    TrainType     VARCHAR(20)        NOT NULL
                  CONSTRAINT CK_Trains_Type CHECK (TrainType IN ('EXPRESS', 'SUPERFAST', 'RAJDHANI', 'SHATABDI', 'PASSENGER')),
    IsActive      BIT                NOT NULL CONSTRAINT DF_Trains_IsActive DEFAULT 1,
    CreatedAt     DATETIME2          NOT NULL CONSTRAINT DF_Trains_CreatedAt DEFAULT SYSDATETIME()
);
GO

/* ---------------------------------------------------------------------
   5. TRAIN ROUTES - ordered stops of a train with stop timings.
      Hop n = stretch between StopSequence n and n + 1.
      DayOffset 0 = day the train leaves its origin, 1 = next day, ...
   --------------------------------------------------------------------- */
CREATE TABLE TrainRoutes (
    RouteId              INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TrainRoutes PRIMARY KEY,
    TrainId              INT          NOT NULL,
    StationId            INT          NOT NULL,
    StopSequence         INT          NOT NULL CONSTRAINT CK_TrainRoutes_Seq CHECK (StopSequence >= 1),
    DistanceFromOriginKm INT          NOT NULL CONSTRAINT CK_TrainRoutes_Dist CHECK (DistanceFromOriginKm >= 0),
    ArrivalTime          TIME(0)      NULL,      -- NULL at origin station
    DepartureTime        TIME(0)      NULL,      -- NULL at final station
    DayOffset            INT          NOT NULL CONSTRAINT DF_TrainRoutes_DayOffset DEFAULT 0
                         CONSTRAINT CK_TrainRoutes_DayOffset CHECK (DayOffset >= 0),
    IsActive             BIT          NOT NULL CONSTRAINT DF_TrainRoutes_IsActive DEFAULT 1,
    CONSTRAINT FK_TrainRoutes_Trains   FOREIGN KEY (TrainId)   REFERENCES Trains(TrainId),
    CONSTRAINT FK_TrainRoutes_Stations FOREIGN KEY (StationId) REFERENCES Stations(StationId),
    CONSTRAINT UQ_TrainRoutes_TrainSeq     UNIQUE (TrainId, StopSequence),
    CONSTRAINT UQ_TrainRoutes_TrainStation UNIQUE (TrainId, StationId)
);
GO

/* ---------------------------------------------------------------------
   6. FARE RULES - one row per class code
   --------------------------------------------------------------------- */
CREATE TABLE FareRules (
    FareRuleId         INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_FareRules PRIMARY KEY,
    ClassCode          VARCHAR(5)     NOT NULL CONSTRAINT UQ_FareRules_ClassCode UNIQUE,
    ClassName          NVARCHAR(50)   NOT NULL,
    RatePerKm          DECIMAL(10,2)  NOT NULL CONSTRAINT CK_FareRules_Rate CHECK (RatePerKm > 0),
    ReservationCharge  DECIMAL(10,2)  NOT NULL CONSTRAINT DF_FareRules_ResCharge DEFAULT 0,
    TaxPercent         DECIMAL(5,2)   NOT NULL CONSTRAINT DF_FareRules_Tax DEFAULT 0
                       CONSTRAINT CK_FareRules_Tax CHECK (TaxPercent BETWEEN 0 AND 100),
    IsActive           BIT            NOT NULL CONSTRAINT DF_FareRules_IsActive DEFAULT 1
);
GO

/* ---------------------------------------------------------------------
   7. TRAVEL CLASSES - classes offered by a train + waiting-list limit
   --------------------------------------------------------------------- */
CREATE TABLE TravelClasses (
    TravelClassId  INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TravelClasses PRIMARY KEY,
    TrainId        INT          NOT NULL,
    ClassCode      VARCHAR(5)   NOT NULL,
    WaitlistLimit  INT          NOT NULL CONSTRAINT DF_TravelClasses_WL DEFAULT 10
                   CONSTRAINT CK_TravelClasses_WL CHECK (WaitlistLimit >= 0),
    IsActive       BIT          NOT NULL CONSTRAINT DF_TravelClasses_IsActive DEFAULT 1,
    CONSTRAINT FK_TravelClasses_Trains    FOREIGN KEY (TrainId)   REFERENCES Trains(TrainId),
    CONSTRAINT FK_TravelClasses_FareRules FOREIGN KEY (ClassCode) REFERENCES FareRules(ClassCode),
    CONSTRAINT UQ_TravelClasses_TrainClass UNIQUE (TrainId, ClassCode)
);
GO

/* ---------------------------------------------------------------------
   8. SEATS - physical seats / berths of a train class
   --------------------------------------------------------------------- */
CREATE TABLE Seats (
    SeatId         INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Seats PRIMARY KEY,
    TravelClassId  INT          NOT NULL,
    CoachNumber    VARCHAR(5)   NOT NULL,       -- e.g. S1, B2, A1
    SeatNumber     INT          NOT NULL CONSTRAINT CK_Seats_Number CHECK (SeatNumber > 0),
    BerthType      VARCHAR(12)  NOT NULL
                   CONSTRAINT CK_Seats_Berth CHECK (BerthType IN ('LOWER', 'MIDDLE', 'UPPER', 'SIDE_LOWER', 'SIDE_UPPER', 'SEAT')),
    IsActive       BIT          NOT NULL CONSTRAINT DF_Seats_IsActive DEFAULT 1,
    CONSTRAINT FK_Seats_TravelClasses FOREIGN KEY (TravelClassId) REFERENCES TravelClasses(TravelClassId),
    CONSTRAINT UQ_Seats_ClassCoachSeat UNIQUE (TravelClassId, CoachNumber, SeatNumber)
);
GO

/* ---------------------------------------------------------------------
   9. TRAIN SCHEDULES - one row per train run (origin departure date only)
   --------------------------------------------------------------------- */
CREATE TABLE TrainSchedules (
    ScheduleId           INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TrainSchedules PRIMARY KEY,
    TrainId              INT          NOT NULL,
    OriginDepartureDate  DATE         NOT NULL,
    Status               VARCHAR(20)  NOT NULL CONSTRAINT DF_TrainSchedules_Status DEFAULT 'OPEN'
                         CONSTRAINT CK_TrainSchedules_Status CHECK (Status IN ('OPEN', 'CHART_PREPARED', 'DEPARTED', 'CANCELLED')),
    IsActive             BIT          NOT NULL CONSTRAINT DF_TrainSchedules_IsActive DEFAULT 1,
    CONSTRAINT FK_TrainSchedules_Trains FOREIGN KEY (TrainId) REFERENCES Trains(TrainId),
    CONSTRAINT UQ_TrainSchedules_TrainDate UNIQUE (TrainId, OriginDepartureDate)
);
GO

/* ---------------------------------------------------------------------
   10. CANCELLATION RULES - configurable refund tiers
       Tier applies when  MinHoursBefore < hoursLeft <= MaxHoursBefore
       (MaxHoursBefore NULL = no upper bound)
   --------------------------------------------------------------------- */
CREATE TABLE CancellationRules (
    CancellationRuleId  INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_CancellationRules PRIMARY KEY,
    MinHoursBefore      INT           NOT NULL CONSTRAINT CK_CancRules_Min CHECK (MinHoursBefore >= 0),
    MaxHoursBefore      INT           NULL,
    ChargePercent       DECIMAL(5,2)  NOT NULL CONSTRAINT CK_CancRules_Pct CHECK (ChargePercent BETWEEN 0 AND 100),
    IsActive            BIT           NOT NULL CONSTRAINT DF_CancRules_IsActive DEFAULT 1,
    CONSTRAINT CK_CancRules_Range CHECK (MaxHoursBefore IS NULL OR MaxHoursBefore > MinHoursBefore)
);
GO

/* ---------------------------------------------------------------------
   11. BOOKINGS - one row per PNR
   --------------------------------------------------------------------- */
CREATE TABLE Bookings (
    BookingId              INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Bookings PRIMARY KEY,
    PNR                    CHAR(10)       NOT NULL CONSTRAINT UQ_Bookings_PNR UNIQUE
                           CONSTRAINT CK_Bookings_PNR CHECK (PNR NOT LIKE '%[^0-9]%'),
    UserId                 INT            NOT NULL,
    ScheduleId             INT            NOT NULL,
    TravelClassId          INT            NOT NULL,
    SourceStationId        INT            NOT NULL,
    DestinationStationId   INT            NOT NULL,
    JourneyDate            DATE           NOT NULL,  -- date the train departs the boarding station
    BookingDate            DATETIME2      NOT NULL CONSTRAINT DF_Bookings_Date DEFAULT SYSDATETIME(),
    TotalFare              DECIMAL(10,2)  NOT NULL CONSTRAINT CK_Bookings_Fare CHECK (TotalFare >= 0),
    Status                 VARCHAR(25)    NOT NULL
                           CONSTRAINT CK_Bookings_Status CHECK (Status IN ('WAITLISTED', 'CONFIRMED', 'PARTIALLY_CANCELLED', 'CANCELLED')),
    CONSTRAINT FK_Bookings_Users          FOREIGN KEY (UserId)               REFERENCES Users(UserId),
    CONSTRAINT FK_Bookings_Schedules      FOREIGN KEY (ScheduleId)           REFERENCES TrainSchedules(ScheduleId),
    CONSTRAINT FK_Bookings_TravelClasses  FOREIGN KEY (TravelClassId)        REFERENCES TravelClasses(TravelClassId),
    CONSTRAINT FK_Bookings_SourceStation  FOREIGN KEY (SourceStationId)      REFERENCES Stations(StationId),
    CONSTRAINT FK_Bookings_DestStation    FOREIGN KEY (DestinationStationId) REFERENCES Stations(StationId),
    CONSTRAINT CK_Bookings_Stations CHECK (SourceStationId <> DestinationStationId)
);
GO

/* ---------------------------------------------------------------------
   12. BOOKING PASSENGERS - travellers on a PNR (1..6), independent of Users
   --------------------------------------------------------------------- */
CREATE TABLE BookingPassengers (
    BookingPassengerId  INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_BookingPassengers PRIMARY KEY,
    BookingId           INT            NOT NULL,
    Name                NVARCHAR(100)  NOT NULL,
    Age                 INT            NOT NULL CONSTRAINT CK_BP_Age CHECK (Age BETWEEN 1 AND 120),
    Gender              CHAR(1)        NOT NULL CONSTRAINT CK_BP_Gender CHECK (Gender IN ('M', 'F', 'O')),
    Status              VARCHAR(12)    NOT NULL
                        CONSTRAINT CK_BP_Status CHECK (Status IN ('CONFIRMED', 'WAITLISTED', 'CANCELLED')),
    WaitlistNumber      INT            NULL,      -- WL n, only while WAITLISTED
    SeatId              INT            NULL,      -- set only while CONFIRMED
    Fare                DECIMAL(10,2)  NOT NULL CONSTRAINT CK_BP_Fare CHECK (Fare >= 0),
    CancelledAt         DATETIME2      NULL,
    CONSTRAINT FK_BP_Bookings FOREIGN KEY (BookingId) REFERENCES Bookings(BookingId),
    CONSTRAINT FK_BP_Seats    FOREIGN KEY (SeatId)    REFERENCES Seats(SeatId),
    CONSTRAINT CK_BP_Waitlist CHECK (
        (Status = 'WAITLISTED' AND WaitlistNumber IS NOT NULL AND WaitlistNumber > 0 AND SeatId IS NULL)
     OR (Status = 'CONFIRMED'  AND WaitlistNumber IS NULL AND SeatId IS NOT NULL)
     OR (Status = 'CANCELLED'  AND WaitlistNumber IS NULL)
    )
);
GO

/* ---------------------------------------------------------------------
   13. SEAT RESERVATIONS - one row per seat per route hop.
       UNIQUE (ScheduleId, SeatId, HopSequence) makes SQL Server itself
       reject any overlapping reservation, even under concurrent JDBC
       transactions. Rows are deleted when the seat is released.
   --------------------------------------------------------------------- */
CREATE TABLE SeatReservations (
    SeatReservationId   INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_SeatReservations PRIMARY KEY,
    ScheduleId          INT  NOT NULL,
    SeatId              INT  NOT NULL,
    HopSequence         INT  NOT NULL CONSTRAINT CK_SR_Hop CHECK (HopSequence >= 1),
    BookingPassengerId  INT  NOT NULL,
    CONSTRAINT FK_SR_Schedules         FOREIGN KEY (ScheduleId)         REFERENCES TrainSchedules(ScheduleId),
    CONSTRAINT FK_SR_Seats             FOREIGN KEY (SeatId)             REFERENCES Seats(SeatId),
    CONSTRAINT FK_SR_BookingPassengers FOREIGN KEY (BookingPassengerId) REFERENCES BookingPassengers(BookingPassengerId),
    CONSTRAINT UQ_SR_ScheduleSeatHop UNIQUE (ScheduleId, SeatId, HopSequence)
);
GO

/* ---------------------------------------------------------------------
   14. PAYMENT TRANSACTIONS - simulated payments and refunds
   --------------------------------------------------------------------- */
CREATE TABLE PaymentTransactions (
    TransactionId       INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_PaymentTransactions PRIMARY KEY,
    BookingId           INT            NOT NULL,
    BookingPassengerId  INT            NULL,      -- set for per-traveller refunds
    Type                VARCHAR(10)    NOT NULL CONSTRAINT CK_PT_Type CHECK (Type IN ('PAYMENT', 'REFUND')),
    Amount              DECIMAL(10,2)  NOT NULL CONSTRAINT CK_PT_Amount CHECK (Amount >= 0),
    CancellationCharge  DECIMAL(10,2)  NOT NULL CONSTRAINT DF_PT_CancCharge DEFAULT 0,
    TransactionDate     DATETIME2      NOT NULL CONSTRAINT DF_PT_Date DEFAULT SYSDATETIME(),
    Remarks             NVARCHAR(200)  NULL,
    CONSTRAINT FK_PT_Bookings          FOREIGN KEY (BookingId)          REFERENCES Bookings(BookingId),
    CONSTRAINT FK_PT_BookingPassengers FOREIGN KEY (BookingPassengerId) REFERENCES BookingPassengers(BookingPassengerId)
);
GO

/* ---------------------------------------------------------------------
   15. AUDIT LOGS
   --------------------------------------------------------------------- */
CREATE TABLE AuditLogs (
    AuditId      BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_AuditLogs PRIMARY KEY,
    UserId       INT            NULL,             -- NULL for system actions
    Action       VARCHAR(50)    NOT NULL,         -- e.g. BOOKING_CREATED, TRAIN_DEACTIVATED
    EntityName   VARCHAR(50)    NOT NULL,
    EntityId     VARCHAR(20)    NULL,
    Details      NVARCHAR(1000) NULL,
    CreatedAt    DATETIME2      NOT NULL CONSTRAINT DF_AuditLogs_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT FK_AuditLogs_Users FOREIGN KEY (UserId) REFERENCES Users(UserId)
);
GO

/* ---------------------------------------------------------------------
   INDEXES for search, availability and waiting-list queries
   --------------------------------------------------------------------- */
CREATE INDEX IX_TrainRoutes_Station        ON TrainRoutes (StationId, TrainId) INCLUDE (StopSequence, DayOffset);
CREATE INDEX IX_TrainSchedules_Date        ON TrainSchedules (OriginDepartureDate, TrainId);
CREATE INDEX IX_Bookings_User              ON Bookings (UserId, BookingDate DESC);
CREATE INDEX IX_Bookings_ScheduleClass     ON Bookings (ScheduleId, TravelClassId);
CREATE INDEX IX_BP_Booking                 ON BookingPassengers (BookingId);
CREATE INDEX IX_BP_Waitlist                ON BookingPassengers (WaitlistNumber) WHERE Status = 'WAITLISTED';
CREATE INDEX IX_SR_BookingPassenger        ON SeatReservations (BookingPassengerId);
CREATE INDEX IX_PT_Booking                 ON PaymentTransactions (BookingId);
CREATE INDEX IX_AuditLogs_CreatedAt        ON AuditLogs (CreatedAt DESC);
GO

PRINT 'RailwayDB schema created successfully.';
GO

/* =====================================================================
   Railway Management System - Reference & Sample Data
   Run after schema.sql:  sqlcmd -S localhost -E -i database/seed.sql

   NOTE: No administrator is seeded. The application creates the first
   admin on first run (password stored as a PBKDF2 hash).
   ===================================================================== */

USE RailwayDB;
GO

SET NOCOUNT ON;

/* ---------- Fare rules (configurable, not official railway fares) ---------- */
INSERT INTO FareRules (ClassCode, ClassName, RatePerKm, ReservationCharge, TaxPercent) VALUES
    ('SL', 'Sleeper',        0.60,  20.00, 0.00),
    ('3A', 'AC 3 Tier',      1.60,  40.00, 5.00),
    ('2A', 'AC 2 Tier',      2.40,  50.00, 5.00),
    ('1A', 'AC First Class', 4.00,  60.00, 5.00),
    ('CC', 'AC Chair Car',   1.30,  40.00, 5.00);

/* ---------- Default cancellation tiers ----------
   > 24 h before departure from boarding station : 10 %
   0 - 24 h before departure                      : 50 %
   after departure                                : not allowed (enforced in code) */
INSERT INTO CancellationRules (MinHoursBefore, MaxHoursBefore, ChargePercent) VALUES
    (24, NULL, 10.00),
    (0,  24,   50.00);

/* ---------- Stations ---------- */
INSERT INTO Stations (StationCode, StationName, City, State) VALUES
    ('NDLS', 'New Delhi',              'New Delhi', 'Delhi'),
    ('AGC',  'Agra Cantt',             'Agra',      'Uttar Pradesh'),
    ('GWL',  'Gwalior Junction',       'Gwalior',   'Madhya Pradesh'),
    ('BPL',  'Bhopal Junction',        'Bhopal',    'Madhya Pradesh'),
    ('NGP',  'Nagpur Junction',        'Nagpur',    'Maharashtra'),
    ('PUNE', 'Pune Junction',          'Pune',      'Maharashtra'),
    ('CSMT', 'Mumbai CSMT',            'Mumbai',    'Maharashtra');

/* ---------- Sample train 12001 : NDLS -> NGP (overnight) ---------- */
INSERT INTO Trains (TrainNumber, TrainName, TrainType) VALUES
    ('12001', 'Central India Express', 'SUPERFAST');

DECLARE @TrainId INT = SCOPE_IDENTITY();

INSERT INTO TrainRoutes (TrainId, StationId, StopSequence, DistanceFromOriginKm, ArrivalTime, DepartureTime, DayOffset)
SELECT @TrainId, s.StationId, r.Seq, r.Km, r.Arr, r.Dep, r.DayOff
FROM (VALUES
        ('NDLS', 1,    0, NULL,       '20:00:00', 0),
        ('AGC',  2,  195, '22:45:00', '22:50:00', 0),
        ('GWL',  3,  313, '00:35:00', '00:40:00', 1),
        ('BPL',  4,  702, '05:30:00', '05:40:00', 1),
        ('NGP',  5, 1092, '11:30:00', NULL,       1)
     ) AS r(Code, Seq, Km, Arr, Dep, DayOff)
JOIN Stations s ON s.StationCode = r.Code;

INSERT INTO TravelClasses (TrainId, ClassCode, WaitlistLimit) VALUES
    (@TrainId, 'SL', 10),
    (@TrainId, '3A', 10);

/* 8 sleeper berths in coach S1 and 6 AC-3 berths in coach B1 (small on purpose for testing) */
INSERT INTO Seats (TravelClassId, CoachNumber, SeatNumber, BerthType)
SELECT tc.TravelClassId, 'S1', n.Num,
       CASE n.Num % 8 WHEN 1 THEN 'LOWER' WHEN 2 THEN 'MIDDLE' WHEN 3 THEN 'UPPER'
                      WHEN 4 THEN 'LOWER' WHEN 5 THEN 'MIDDLE' WHEN 6 THEN 'UPPER'
                      WHEN 7 THEN 'SIDE_LOWER' ELSE 'SIDE_UPPER' END
FROM TravelClasses tc
CROSS JOIN (VALUES (1),(2),(3),(4),(5),(6),(7),(8)) AS n(Num)
WHERE tc.TrainId = @TrainId AND tc.ClassCode = 'SL';

INSERT INTO Seats (TravelClassId, CoachNumber, SeatNumber, BerthType)
SELECT tc.TravelClassId, 'B1', n.Num,
       CASE n.Num % 3 WHEN 1 THEN 'LOWER' WHEN 2 THEN 'MIDDLE' ELSE 'UPPER' END
FROM TravelClasses tc
CROSS JOIN (VALUES (1),(2),(3),(4),(5),(6)) AS n(Num)
WHERE tc.TrainId = @TrainId AND tc.ClassCode = '3A';

/* Next 7 train runs starting tomorrow */
INSERT INTO TrainSchedules (TrainId, OriginDepartureDate)
SELECT @TrainId, DATEADD(DAY, d.N, CAST(GETDATE() AS DATE))
FROM (VALUES (1),(2),(3),(4),(5),(6),(7)) AS d(N);
GO

PRINT 'Seed data inserted successfully.';
GO

package com.railway.dao;

import com.railway.model.ClassSeatCount;
import com.railway.model.JourneySegment;
import com.railway.model.TrainSearchResult;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Read-only queries behind train search and seat availability. */
public class TrainSearchDao {

    /**
     * Finds open runs whose route visits the source before the destination. The
     * journey date is the date the train leaves the source, so the run's origin date
     * is the journey date minus the source stop's DayOffset.
     */
    public List<TrainSearchResult> search(Connection connection, int sourceStationId, int destinationStationId,
                                          LocalDate journeyDate) throws SQLException {
        String sql = """
                SELECT sch.ScheduleId, t.TrainId, t.TrainNumber, t.TrainName, sch.OriginDepartureDate,
                       srcSt.StationCode AS SrcCode, dstSt.StationCode AS DstCode,
                       src.StopSequence AS SrcSeq, dst.StopSequence AS DstSeq,
                       src.DepartureTime AS SrcDeparture, src.DayOffset AS SrcDayOffset,
                       dst.ArrivalTime AS DstArrival, dst.DayOffset AS DstDayOffset,
                       dst.DistanceFromOriginKm - src.DistanceFromOriginKm AS DistanceKm
                FROM TrainRoutes src
                JOIN TrainRoutes dst ON dst.TrainId = src.TrainId AND dst.StopSequence > src.StopSequence
                JOIN Trains t ON t.TrainId = src.TrainId
                JOIN Stations srcSt ON srcSt.StationId = src.StationId
                JOIN Stations dstSt ON dstSt.StationId = dst.StationId
                JOIN TrainSchedules sch ON sch.TrainId = t.TrainId
                     AND sch.OriginDepartureDate = DATEADD(DAY, -src.DayOffset, ?)
                WHERE src.StationId = ? AND dst.StationId = ?
                  AND src.IsActive = 1 AND dst.IsActive = 1 AND t.IsActive = 1
                  AND srcSt.IsActive = 1 AND dstSt.IsActive = 1
                  AND sch.IsActive = 1 AND sch.Status = 'OPEN'
                ORDER BY src.DepartureTime""";
        List<TrainSearchResult> results = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(journeyDate));
            ps.setInt(2, sourceStationId);
            ps.setInt(3, destinationStationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapResult(rs, sourceStationId, destinationStationId));
                }
            }
        }
        return results;
    }

    /** Seat and waiting-list counts for every active class of the train, in one query. */
    public List<ClassSeatCount> countSeatsByClass(Connection connection, int scheduleId, int trainId,
                                                  JourneySegment segment) throws SQLException {
        String sql = """
                SELECT g.TravelClassId, g.ClassCode, g.ClassName, g.TotalSeats, g.FreeSeats, g.WaitlistLimit,
                       (SELECT COUNT(*) FROM BookingPassengers bp
                        JOIN Bookings b ON b.BookingId = bp.BookingId
                        WHERE b.ScheduleId = ? AND b.TravelClassId = g.TravelClassId
                          AND bp.Status = 'WAITLISTED') AS WaitlistCount
                FROM (
                    SELECT tc.TravelClassId, tc.ClassCode, fr.ClassName, tc.WaitlistLimit,
                           COUNT(s.SeatId) AS TotalSeats,
                           COUNT(s.SeatId) - COUNT(occupied.SeatId) AS FreeSeats
                    FROM TravelClasses tc
                    JOIN FareRules fr ON fr.ClassCode = tc.ClassCode
                    LEFT JOIN Seats s ON s.TravelClassId = tc.TravelClassId AND s.IsActive = 1
                    LEFT JOIN (SELECT DISTINCT SeatId FROM SeatReservations
                               WHERE ScheduleId = ? AND HopSequence BETWEEN ? AND ?) occupied
                           ON occupied.SeatId = s.SeatId
                    WHERE tc.TrainId = ? AND tc.IsActive = 1
                    GROUP BY tc.TravelClassId, tc.ClassCode, fr.ClassName, tc.WaitlistLimit
                ) g
                ORDER BY g.ClassCode""";
        List<ClassSeatCount> counts = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            ps.setInt(2, scheduleId);
            ps.setInt(3, segment.firstHop());
            ps.setInt(4, segment.lastHop());
            ps.setInt(5, trainId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.add(new ClassSeatCount(rs.getInt("TravelClassId"), rs.getString("ClassCode"),
                            rs.getString("ClassName"), rs.getInt("TotalSeats"), rs.getInt("FreeSeats"),
                            rs.getInt("WaitlistCount"), rs.getInt("WaitlistLimit")));
                }
            }
        }
        return counts;
    }

    private TrainSearchResult mapResult(ResultSet rs, int sourceStationId, int destinationStationId) throws SQLException {
        LocalDate originDate = rs.getDate("OriginDepartureDate").toLocalDate();
        LocalDateTime departure = LocalDateTime.of(originDate.plusDays(rs.getInt("SrcDayOffset")),
                rs.getTime("SrcDeparture").toLocalTime());
        LocalDateTime arrival = LocalDateTime.of(originDate.plusDays(rs.getInt("DstDayOffset")),
                rs.getTime("DstArrival").toLocalTime());
        return new TrainSearchResult(
                rs.getInt("ScheduleId"),
                rs.getInt("TrainId"),
                rs.getString("TrainNumber"),
                rs.getString("TrainName"),
                originDate,
                sourceStationId,
                destinationStationId,
                rs.getString("SrcCode"),
                rs.getString("DstCode"),
                new JourneySegment(rs.getInt("SrcSeq"), rs.getInt("DstSeq")),
                departure,
                arrival,
                rs.getInt("DistanceKm"));
    }
}

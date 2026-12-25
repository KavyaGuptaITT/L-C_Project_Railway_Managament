package com.railway.dao;

import com.railway.model.BookingSummary;
import com.railway.model.ClassOccupancy;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Aggregate queries for administrator reports. */
public class ReportDao {

    /** Bookings made from {@code from} to {@code to}, both inclusive. */
    public BookingSummary bookingSummary(Connection connection, LocalDate from, LocalDate to) throws SQLException {
        String sql = """
                WITH ranged AS (
                    SELECT BookingId, Status FROM Bookings WHERE BookingDate >= ? AND BookingDate < ?
                )
                SELECT
                    (SELECT COUNT(*) FROM ranged) AS TotalBookings,
                    (SELECT COUNT(*) FROM ranged WHERE Status = 'CONFIRMED') AS ConfirmedBookings,
                    (SELECT COUNT(*) FROM ranged WHERE Status = 'WAITLISTED') AS WaitlistedBookings,
                    (SELECT COUNT(*) FROM ranged WHERE Status = 'PARTIALLY_CANCELLED') AS PartialBookings,
                    (SELECT COUNT(*) FROM ranged WHERE Status = 'CANCELLED') AS CancelledBookings,
                    (SELECT COUNT(*) FROM BookingPassengers bp JOIN ranged r ON r.BookingId = bp.BookingId
                     WHERE bp.Status = 'CONFIRMED') AS ConfirmedTravellers,
                    (SELECT COUNT(*) FROM BookingPassengers bp JOIN ranged r ON r.BookingId = bp.BookingId
                     WHERE bp.Status = 'WAITLISTED') AS WaitlistedTravellers,
                    (SELECT COUNT(*) FROM BookingPassengers bp JOIN ranged r ON r.BookingId = bp.BookingId
                     WHERE bp.Status = 'CANCELLED') AS CancelledTravellers,
                    (SELECT COALESCE(SUM(p.Amount), 0) FROM PaymentTransactions p JOIN ranged r ON r.BookingId = p.BookingId
                     WHERE p.Type = 'PAYMENT') AS Collected,
                    (SELECT COALESCE(SUM(p.Amount), 0) FROM PaymentTransactions p JOIN ranged r ON r.BookingId = p.BookingId
                     WHERE p.Type = 'REFUND') AS Refunded,
                    (SELECT COALESCE(SUM(p.CancellationCharge), 0) FROM PaymentTransactions p
                     JOIN ranged r ON r.BookingId = p.BookingId WHERE p.Type = 'REFUND') AS Charges""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to.plusDays(1)));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new BookingSummary(from, to,
                        rs.getInt("TotalBookings"), rs.getInt("ConfirmedBookings"), rs.getInt("WaitlistedBookings"),
                        rs.getInt("PartialBookings"), rs.getInt("CancelledBookings"),
                        rs.getInt("ConfirmedTravellers"), rs.getInt("WaitlistedTravellers"),
                        rs.getInt("CancelledTravellers"),
                        money(rs, "Collected"), money(rs, "Refunded"), money(rs, "Charges"));
            }
        }
    }

    public List<ClassOccupancy> occupancyBySchedule(Connection connection, int scheduleId) throws SQLException {
        String sql = """
                SELECT tc.ClassCode,
                       (SELECT COUNT(*) FROM Seats s WHERE s.TravelClassId = tc.TravelClassId AND s.IsActive = 1) AS TotalSeats,
                       (SELECT COUNT(*) FROM BookingPassengers bp JOIN Bookings b ON b.BookingId = bp.BookingId
                        WHERE b.ScheduleId = sch.ScheduleId AND b.TravelClassId = tc.TravelClassId
                          AND bp.Status = 'CONFIRMED') AS Confirmed,
                       (SELECT COUNT(*) FROM BookingPassengers bp JOIN Bookings b ON b.BookingId = bp.BookingId
                        WHERE b.ScheduleId = sch.ScheduleId AND b.TravelClassId = tc.TravelClassId
                          AND bp.Status = 'WAITLISTED') AS Waitlisted,
                       COALESCE((SELECT MAX(hop.SeatsUsed) FROM (
                            SELECT COUNT(*) AS SeatsUsed FROM SeatReservations r
                            JOIN Seats s ON s.SeatId = r.SeatId
                            WHERE r.ScheduleId = sch.ScheduleId AND s.TravelClassId = tc.TravelClassId
                            GROUP BY r.HopSequence) hop), 0) AS BusiestHop
                FROM TrainSchedules sch
                JOIN TravelClasses tc ON tc.TrainId = sch.TrainId
                WHERE sch.ScheduleId = ?
                ORDER BY tc.ClassCode""";
        List<ClassOccupancy> lines = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lines.add(new ClassOccupancy(rs.getString("ClassCode"), rs.getInt("TotalSeats"),
                            rs.getInt("Confirmed"), rs.getInt("Waitlisted"), rs.getInt("BusiestHop")));
                }
            }
        }
        return lines;
    }

    private BigDecimal money(ResultSet rs, String column) throws SQLException {
        return rs.getBigDecimal(column).setScale(2);
    }
}

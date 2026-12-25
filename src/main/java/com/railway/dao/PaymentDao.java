package com.railway.dao;

import com.railway.model.PaymentTransaction;
import com.railway.model.enums.PaymentType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the PaymentTransactions table (simulated payments and refunds). */
public class PaymentDao {

    public void insertPayment(Connection connection, int bookingId, BigDecimal amount) throws SQLException {
        insert(connection, bookingId, Optional.empty(), PaymentType.PAYMENT, amount, BigDecimal.ZERO,
                "Simulated payment for booking");
    }

    public void insertRefund(Connection connection, int bookingId, int travellerId, BigDecimal refund,
                             BigDecimal cancellationCharge, String remarks) throws SQLException {
        insert(connection, bookingId, Optional.of(travellerId), PaymentType.REFUND, refund, cancellationCharge, remarks);
    }

    public List<PaymentTransaction> findByBooking(Connection connection, int bookingId) throws SQLException {
        String sql = """
                SELECT TransactionId, BookingId, BookingPassengerId, Type, Amount, CancellationCharge,
                       TransactionDate, COALESCE(Remarks, '') AS Remarks
                FROM PaymentTransactions WHERE BookingId = ? ORDER BY TransactionId""";
        List<PaymentTransaction> payments = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    payments.add(mapPayment(rs));
                }
            }
        }
        return payments;
    }

    private void insert(Connection connection, int bookingId, Optional<Integer> travellerId, PaymentType type,
                        BigDecimal amount, BigDecimal cancellationCharge, String remarks) throws SQLException {
        String sql = """
                INSERT INTO PaymentTransactions (BookingId, BookingPassengerId, Type, Amount, CancellationCharge, Remarks)
                VALUES (?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            JdbcValues.setOptionalInt(ps, 2, travellerId);
            ps.setString(3, type.name());
            ps.setBigDecimal(4, amount);
            ps.setBigDecimal(5, cancellationCharge);
            ps.setString(6, remarks);
            ps.executeUpdate();
        }
    }

    private PaymentTransaction mapPayment(ResultSet rs) throws SQLException {
        return new PaymentTransaction(
                rs.getInt("TransactionId"),
                rs.getInt("BookingId"),
                JdbcValues.optionalInt(rs, "BookingPassengerId"),
                PaymentType.valueOf(rs.getString("Type")),
                rs.getBigDecimal("Amount"),
                rs.getBigDecimal("CancellationCharge"),
                JdbcValues.dateTime(rs, "TransactionDate"),
                rs.getString("Remarks"));
    }
}

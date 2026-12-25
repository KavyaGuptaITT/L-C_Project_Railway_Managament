package com.railway.service;

import com.railway.dao.LockDao;
import com.railway.dao.PaymentDao;
import com.railway.dao.SeatReservationDao;
import com.railway.dao.TravellerDao;
import com.railway.exception.BusinessRuleException;
import com.railway.model.PromotionNotice;
import com.railway.model.Seat;
import com.railway.model.Traveller;
import com.railway.model.WaitlistEntry;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Waiting-list rules: numbering, segment-aware promotion and bulk cancellation.
 * Every public method expects the caller's transaction and locks the waiting list
 * of the (schedule, class) first, so WL numbers stay consecutive under concurrency.
 */
public class WaitlistManager {

    private final LockDao lockDao;
    private final TravellerDao travellerDao;
    private final SeatReservationDao seatReservationDao;
    private final PaymentDao paymentDao;
    private final SeatAllocator seatAllocator;
    private final BookingStatusUpdater bookingStatusUpdater;
    private final Clock clock;

    public WaitlistManager(LockDao lockDao, TravellerDao travellerDao, SeatReservationDao seatReservationDao,
                           PaymentDao paymentDao, SeatAllocator seatAllocator,
                           BookingStatusUpdater bookingStatusUpdater, Clock clock) {
        this.lockDao = lockDao;
        this.travellerDao = travellerDao;
        this.seatReservationDao = seatReservationDao;
        this.paymentDao = paymentDao;
        this.seatAllocator = seatAllocator;
        this.bookingStatusUpdater = bookingStatusUpdater;
        this.clock = clock;
    }

    public void lock(Connection connection, int scheduleId, int travelClassId) throws SQLException {
        if (!lockDao.acquireWaitlistLock(connection, scheduleId, travelClassId)) {
            throw new BusinessRuleException("The system is busy with another booking for this train. Please try again.");
        }
    }

    public int currentLength(Connection connection, int scheduleId, int travelClassId) throws SQLException {
        return travellerDao.countWaitlisted(connection, scheduleId, travelClassId);
    }

    /** Removes one traveller's WL position and moves everyone behind them forward. */
    public void removeFromWaitlist(Connection connection, int scheduleId, int travelClassId,
                                   Traveller traveller) throws SQLException {
        int position = traveller.waitlistNumber().orElseThrow();
        travellerDao.markCancelled(connection, traveller.travellerId(), LocalDateTime.now(clock));
        travellerDao.closeWaitlistGap(connection, scheduleId, travelClassId, position);
    }

    /**
     * Confirms waiting-list travellers in priority order (lowest WL first) whenever a
     * seat is free for their whole segment. An entry whose segment is not free is
     * skipped and keeps its position, so a later entry with a shorter segment can
     * still be promoted.
     */
    public List<PromotionNotice> promoteEligible(Connection connection, int scheduleId,
                                                 int travelClassId) throws SQLException {
        List<PromotionNotice> notices = new ArrayList<>();
        for (WaitlistEntry entry : travellerDao.findWaitlistInPriorityOrder(connection, scheduleId, travelClassId)) {
            Optional<Seat> seat = tryPromote(connection, scheduleId, travelClassId, entry);
            if (seat.isPresent()) {
                int currentPosition = entry.waitlistNumber() - notices.size();
                notices.add(completePromotion(connection, scheduleId, travelClassId, entry, currentPosition, seat.get()));
            }
        }
        return notices;
    }

    /** Cancels every remaining WL traveller with a full refund; returns the total refunded. */
    public BigDecimal cancelAllWithFullRefund(Connection connection, int scheduleId, int travelClassId,
                                              String reason) throws SQLException {
        BigDecimal refunded = BigDecimal.ZERO;
        for (WaitlistEntry entry : travellerDao.findWaitlistInPriorityOrder(connection, scheduleId, travelClassId)) {
            refunded = refunded.add(cancelWithFullRefund(connection, entry, reason));
        }
        return refunded;
    }

    private Optional<Seat> tryPromote(Connection connection, int scheduleId, int travelClassId,
                                      WaitlistEntry entry) throws SQLException {
        List<Seat> freeSeats = seatReservationDao.findFreeSeats(connection, scheduleId, travelClassId, entry.segment());
        return seatAllocator.claimFirstFree(connection, new ArrayDeque<>(freeSeats), seat -> {
            travellerDao.confirm(connection, entry.travellerId(), seat.seatId());
            seatReservationDao.reserve(connection, scheduleId, seat.seatId(), entry.segment(), entry.travellerId());
        });
    }

    private PromotionNotice completePromotion(Connection connection, int scheduleId, int travelClassId,
                                              WaitlistEntry entry, int position, Seat seat) throws SQLException {
        travellerDao.closeWaitlistGap(connection, scheduleId, travelClassId, position);
        bookingStatusUpdater.refresh(connection, entry.bookingId());
        // Report the number the passenger last saw, not the one shifted by earlier promotions in this pass.
        return new PromotionNotice(entry.pnr(), entry.travellerName(), entry.waitlistNumber(), seat.label());
    }

    private BigDecimal cancelWithFullRefund(Connection connection, WaitlistEntry entry, String reason)
            throws SQLException {
        BigDecimal fare = entry.fare();
        travellerDao.markCancelled(connection, entry.travellerId(), LocalDateTime.now(clock));
        paymentDao.insertRefund(connection, entry.bookingId(), entry.travellerId(), fare, BigDecimal.ZERO, reason);
        bookingStatusUpdater.refresh(connection, entry.bookingId());
        return fare;
    }
}

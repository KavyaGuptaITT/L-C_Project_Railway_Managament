package com.railway.service;

import com.railway.dao.CancellationRuleDao;
import com.railway.dao.PaymentDao;
import com.railway.dao.ScheduleDao;
import com.railway.dao.SeatReservationDao;
import com.railway.dao.TravellerDao;
import com.railway.db.TransactionManager;
import com.railway.exception.BusinessRuleException;
import com.railway.exception.ValidationException;
import com.railway.model.BookingJourney;
import com.railway.model.CancellationOutcome;
import com.railway.model.CancellationRule;
import com.railway.model.PromotionNotice;
import com.railway.model.Traveller;
import com.railway.model.TravellerRefund;
import com.railway.model.UserSession;
import com.railway.model.enums.BookingStatus;
import com.railway.service.validation.InputValidator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Cancels some or all travellers of a PNR, records refunds, releases seats and
 * promotes eligible waiting-list travellers, all in one transaction.
 */
public class CancellationService {

    private final TransactionManager transactionManager;
    private final ScheduleDao scheduleDao;
    private final TravellerDao travellerDao;
    private final SeatReservationDao seatReservationDao;
    private final PaymentDao paymentDao;
    private final CancellationRuleDao cancellationRuleDao;
    private final BookingQueryService bookingQueryService;
    private final WaitlistManager waitlistManager;
    private final BookingStatusUpdater bookingStatusUpdater;
    private final CancellationPolicy cancellationPolicy;
    private final AuditService auditService;
    private final Clock clock;

    /** Collaborators grouped so the constructor stays readable. */
    public record Dependencies(TransactionManager transactionManager, ScheduleDao scheduleDao,
                               TravellerDao travellerDao, SeatReservationDao seatReservationDao,
                               PaymentDao paymentDao, CancellationRuleDao cancellationRuleDao,
                               BookingQueryService bookingQueryService, WaitlistManager waitlistManager,
                               BookingStatusUpdater bookingStatusUpdater, CancellationPolicy cancellationPolicy,
                               AuditService auditService, Clock clock) {
    }

    public CancellationService(Dependencies dependencies) {
        this.transactionManager = dependencies.transactionManager();
        this.scheduleDao = dependencies.scheduleDao();
        this.travellerDao = dependencies.travellerDao();
        this.seatReservationDao = dependencies.seatReservationDao();
        this.paymentDao = dependencies.paymentDao();
        this.cancellationRuleDao = dependencies.cancellationRuleDao();
        this.bookingQueryService = dependencies.bookingQueryService();
        this.waitlistManager = dependencies.waitlistManager();
        this.bookingStatusUpdater = dependencies.bookingStatusUpdater();
        this.cancellationPolicy = dependencies.cancellationPolicy();
        this.auditService = dependencies.auditService();
        this.clock = dependencies.clock();
    }

    /**
     * Cancels the travellers with the given ids, or every active traveller when the
     * set is empty. Only the owner of the PNR can cancel it.
     */
    public CancellationOutcome cancel(UserSession passenger, String pnr, Set<Integer> travellerIds) {
        String validPnr = InputValidator.pnr(pnr);
        return transactionManager.inTransaction(connection -> {
            BookingJourney journey = bookingQueryService.requireOwnJourney(connection, passenger, validPnr);
            scheduleDao.findByIdHoldingSharedLock(connection, journey.booking().scheduleId());
            Duration timeLeft = requireBeforeDeparture(journey);
            List<Traveller> targets = selectTargets(travellerDao.findByBooking(connection, journey.booking().bookingId()),
                    travellerIds);
            waitlistManager.lock(connection, journey.booking().scheduleId(), journey.booking().travelClassId());
            List<TravellerRefund> refunds = new ArrayList<>(cancelConfirmed(connection, journey, targets, timeLeft));
            refunds.addAll(cancelWaitlisted(connection, journey, targets));
            List<PromotionNotice> promotions = promoteIfSeatsReleased(connection, journey, targets);
            BookingStatus newStatus = bookingStatusUpdater.refresh(connection, journey.booking().bookingId());
            auditService.record(connection, passenger, new AuditEvent("BOOKING_CANCELLED", "Booking", validPnr,
                    refunds.size() + " traveller(s) cancelled, " + promotions.size() + " WL promotion(s)"));
            return new CancellationOutcome(validPnr, refunds, newStatus, promotions);
        });
    }

    private Duration requireBeforeDeparture(BookingJourney journey) {
        Duration timeLeft = Duration.between(LocalDateTime.now(clock), journey.departure());
        if (timeLeft.isNegative() || timeLeft.isZero()) {
            throw new BusinessRuleException("Cancellation is not allowed after the train has left "
                    + journey.source().code() + ".");
        }
        return timeLeft;
    }

    private List<Traveller> selectTargets(List<Traveller> travellers, Set<Integer> requestedIds) {
        List<Traveller> active = travellers.stream().filter(traveller -> !traveller.isCancelled()).toList();
        if (active.isEmpty()) {
            throw new BusinessRuleException("Every traveller on this booking is already cancelled.");
        }
        if (requestedIds.isEmpty()) {
            return active;
        }
        List<Traveller> selected = active.stream()
                .filter(traveller -> requestedIds.contains(traveller.travellerId()))
                .toList();
        if (selected.size() != requestedIds.size()) {
            throw new ValidationException("Some selected travellers are not active on this booking.");
        }
        return selected;
    }

    /** Records the cancellation and refund first, then releases the seat. */
    private List<TravellerRefund> cancelConfirmed(Connection connection, BookingJourney journey,
                                                  List<Traveller> targets, Duration timeLeft) throws SQLException {
        List<Traveller> confirmed = targets.stream().filter(Traveller::isConfirmed).toList();
        if (confirmed.isEmpty()) {
            return List.of();
        }
        List<CancellationRule> rules = cancellationRuleDao.findActive(connection);
        List<TravellerRefund> refunds = new ArrayList<>();
        for (Traveller traveller : confirmed) {
            BigDecimal charge = cancellationPolicy.chargeFor(traveller.fare(), timeLeft, rules);
            BigDecimal refund = traveller.fare().subtract(charge);
            travellerDao.markCancelled(connection, traveller.travellerId(), LocalDateTime.now(clock));
            paymentDao.insertRefund(connection, journey.booking().bookingId(), traveller.travellerId(), refund, charge,
                    "Cancellation of confirmed traveller " + traveller.name());
            seatReservationDao.releaseForTraveller(connection, traveller.travellerId());
            refunds.add(new TravellerRefund(traveller.name(), traveller.statusText(), traveller.fare(), charge, refund));
        }
        return refunds;
    }

    /**
     * Waiting-list travellers get a full refund. They are processed from the highest
     * WL number down, so closing each gap never shifts a position still to be processed.
     */
    private List<TravellerRefund> cancelWaitlisted(Connection connection, BookingJourney journey,
                                                   List<Traveller> targets) throws SQLException {
        List<Traveller> waitlisted = targets.stream()
                .filter(Traveller::isWaitlisted)
                .sorted(Comparator.comparing((Traveller traveller) -> traveller.waitlistNumber().orElse(0)).reversed())
                .toList();
        List<TravellerRefund> refunds = new ArrayList<>();
        for (Traveller traveller : waitlisted) {
            waitlistManager.removeFromWaitlist(connection, journey.booking().scheduleId(),
                    journey.booking().travelClassId(), traveller);
            paymentDao.insertRefund(connection, journey.booking().bookingId(), traveller.travellerId(),
                    traveller.fare(), BigDecimal.ZERO, "Cancellation of waiting-list traveller " + traveller.name());
            refunds.add(new TravellerRefund(traveller.name(), traveller.statusText(), traveller.fare(),
                    BigDecimal.ZERO, traveller.fare()));
        }
        return refunds;
    }

    private List<PromotionNotice> promoteIfSeatsReleased(Connection connection, BookingJourney journey,
                                                         List<Traveller> targets) throws SQLException {
        boolean seatReleased = targets.stream().anyMatch(Traveller::isConfirmed);
        if (!seatReleased) {
            return List.of();
        }
        return waitlistManager.promoteEligible(connection, journey.booking().scheduleId(),
                journey.booking().travelClassId());
    }
}

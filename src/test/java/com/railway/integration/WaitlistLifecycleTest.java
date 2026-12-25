package com.railway.integration;

import com.railway.exception.BusinessRuleException;
import com.railway.model.BookingDetails;
import com.railway.model.CancellationOutcome;
import com.railway.model.ChartOutcome;
import com.railway.model.Traveller;
import com.railway.model.UserSession;
import com.railway.model.enums.BookingStatus;
import com.railway.model.enums.Role;
import com.railway.service.BookingQueryService;
import com.railway.service.BookingService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Waiting-list rules against a real database: limit, segment-aware promotion and chart preparation. */
class WaitlistLifecycleTest {

    private static TestRailwayFixture fixture;

    @BeforeAll
    static void connect() {
        fixture = TestRailwayFixture.connectIfConfigured().orElse(null);
        assumeTrue(fixture != null, "No database configured; skipping integration test.");
    }

    @AfterAll
    static void cleanUp() throws Exception {
        if (fixture != null) {
            fixture.close();
        }
    }

    @Test
    void partlyAvailableBookingConfirmsWhatFitsAndWaitlistsTheRest() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(3, 2, 10);
        UserSession user = fixture.createPassenger();

        BookingDetails details = booking().book(user, run.request(user, 1, 3, 3));

        assertEquals(2, details.travellers().stream().filter(Traveller::isConfirmed).count());
        assertEquals(1, details.travellers().stream().filter(Traveller::isWaitlisted).count());
        assertEquals(BookingStatus.CONFIRMED, details.booking().status());
    }

    @Test
    void bookingThatWouldExceedWaitlistLimitIsRejectedEntirely() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(3, 1, 1);
        UserSession user = fixture.createPassenger();

        assertThrows(BusinessRuleException.class, () -> booking().book(user, run.request(user, 1, 3, 3)));
        assertEquals(0, fixture.countRows("SELECT COUNT(*) FROM Bookings WHERE ScheduleId = ?", run.scheduleId()));
    }

    /** Example from the problem statement: WL 1 needs a longer segment and keeps its place; WL 2 is promoted. */
    @Test
    void promotionSkipsEntriesWhoseWholeSegmentIsNotFree() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(3, 1, 10);
        UserSession holderOfFirstHop = fixture.createPassenger();
        UserSession holderOfSecondHop = fixture.createPassenger();
        UserSession wantsWholeRoute = fixture.createPassenger();
        UserSession wantsFirstHop = fixture.createPassenger();
        String cancelledPnr = booking().book(holderOfFirstHop, run.request(holderOfFirstHop, 1, 2, 1)).pnr();
        booking().book(holderOfSecondHop, run.request(holderOfSecondHop, 2, 3, 1));
        String longPnr = booking().book(wantsWholeRoute, run.request(wantsWholeRoute, 1, 3, 1)).pnr();
        String shortPnr = booking().book(wantsFirstHop, run.request(wantsFirstHop, 1, 2, 1)).pnr();

        CancellationOutcome outcome = fixture.services().cancellation().cancel(holderOfFirstHop, cancelledPnr, Set.of());

        assertEquals(1, outcome.promotions().size());
        assertEquals(shortPnr, outcome.promotions().get(0).pnr());
        assertEquals(BookingStatus.CONFIRMED, statusOf(wantsFirstHop, shortPnr));
        assertEquals("WL 1", query().getByPnr(wantsWholeRoute, longPnr).travellers().get(0).statusText());
    }

    @Test
    void preparingChartCancelsWaitlistWithFullRefundAndClosesBookings() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(2, 1, 5);
        UserSession user = fixture.createPassenger();
        booking().book(user, run.request(user, 1, 2, 1));
        BookingDetails waitlisted = booking().book(user, run.request(user, 1, 2, 2));
        UserSession admin = new UserSession(user.userId(), user.loginId(), Role.ADMIN);

        ChartOutcome outcome = fixture.services().chart().prepareChart(admin, run.scheduleId());

        assertEquals(2, outcome.cancelledWaitlisted());
        assertEquals(0, outcome.refunded().compareTo(waitlisted.booking().totalFare()));
        assertEquals(BookingStatus.CANCELLED, statusOf(user, waitlisted.pnr()));
        assertThrows(BusinessRuleException.class, () -> booking().book(user, run.request(user, 1, 2, 1)));
    }

    @Test
    void cancellingConfirmedSeatChargesTheTierForTheTimeLeftAndReleasesTheSeat() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(2, 1, 5);
        UserSession user = fixture.createPassenger();
        BookingDetails booked = booking().book(user, run.request(user, 1, 2, 1));
        BigDecimal fare = booked.travellers().get(0).fare();
        BigDecimal expectedPercent = Duration.between(LocalDateTime.now(), booked.journey().departure()).toMinutes() > 24 * 60
                ? new BigDecimal("10") : new BigDecimal("50");

        CancellationOutcome outcome = fixture.services().cancellation().cancel(user, booked.pnr(), Set.of());

        BigDecimal expectedCharge = fare.multiply(expectedPercent).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        assertEquals(expectedCharge, outcome.refunds().get(0).cancellationCharge());
        assertEquals(fare.subtract(expectedCharge), outcome.totalRefund());
        assertEquals(BookingStatus.CANCELLED, outcome.newStatus());
        assertEquals(0, fixture.countRows("SELECT COUNT(*) FROM SeatReservations WHERE ScheduleId = ?", run.scheduleId()));
    }

    private BookingService booking() {
        return fixture.services().booking();
    }

    private BookingQueryService query() {
        return fixture.services().bookingQuery();
    }

    private BookingStatus statusOf(UserSession owner, String pnr) {
        return query().getByPnr(owner, pnr).booking().status();
    }
}

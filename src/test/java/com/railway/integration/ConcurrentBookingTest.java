package com.railway.integration;

import com.railway.model.BookingDetails;
import com.railway.model.Traveller;
import com.railway.model.UserSession;
import com.railway.service.BookingService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Phase 8 requirement: several threads book the last seat on overlapping segments
 * at the same moment; exactly one gets it and the others go to the waiting list.
 * Needs a configured database (config/config.properties); skipped otherwise.
 */
class ConcurrentBookingTest {

    private static final int THREADS = 8;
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
    void lastSeatOnOverlappingSegmentsIsGivenToExactlyOneTraveller() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(3, 1, 10);
        List<Callable<BookingDetails>> attempts = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            UserSession user = fixture.createPassenger();
            int fromStop = i % 2 == 0 ? 1 : 2;
            attempts.add(() -> fixture.services().booking().book(user, run.request(user, fromStop, 3, 1)));
        }

        List<Traveller> travellers = runSimultaneously(attempts);

        assertEquals(1, travellers.stream().filter(Traveller::isConfirmed).count());
        assertEquals(THREADS - 1, travellers.stream().filter(Traveller::isWaitlisted).count());
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), travellers.stream().filter(Traveller::isWaitlisted)
                .map(traveller -> traveller.waitlistNumber().orElseThrow()).sorted().toList());
    }

    @Test
    void sameSeatIsReusedForNonOverlappingSegments() throws Exception {
        TestRailwayFixture.TestRun run = fixture.createRun(3, 1, 10);
        UserSession first = fixture.createPassenger();
        UserSession second = fixture.createPassenger();
        BookingService booking = fixture.services().booking();

        List<Traveller> travellers = runSimultaneously(List.of(
                () -> booking.book(first, run.request(first, 1, 2, 1)),
                () -> booking.book(second, run.request(second, 2, 3, 1))));

        assertEquals(2, travellers.stream().filter(Traveller::isConfirmed).count());
        assertEquals(2, fixture.countRows("SELECT COUNT(*) FROM SeatReservations WHERE ScheduleId = ?", run.scheduleId()));
    }

    private List<Traveller> runSimultaneously(List<Callable<BookingDetails>> attempts) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(attempts.size());
        CountDownLatch startSignal = new CountDownLatch(1);
        try {
            List<Future<BookingDetails>> futures = new ArrayList<>();
            for (Callable<BookingDetails> attempt : attempts) {
                futures.add(pool.submit(() -> {
                    startSignal.await();
                    return attempt.call();
                }));
            }
            startSignal.countDown();
            List<Traveller> travellers = new ArrayList<>();
            for (Future<BookingDetails> future : futures) {
                travellers.addAll(future.get(60, TimeUnit.SECONDS).travellers());
            }
            return travellers;
        } finally {
            pool.shutdownNow();
        }
    }
}

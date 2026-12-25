package com.railway.service;

import com.railway.dao.BookingDao;
import com.railway.dao.RouteDao;
import com.railway.dao.ScheduleDao;
import com.railway.dao.TravelClassDao;
import com.railway.db.TransactionManager;
import com.railway.exception.BusinessRuleException;
import com.railway.exception.ValidationException;
import com.railway.model.RouteStop;
import com.railway.model.ScheduleSummary;
import com.railway.model.Train;
import com.railway.model.TrainSchedule;
import com.railway.model.UserSession;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Administrator maintenance of train runs (one run per origin departure date). */
public class ScheduleService {

    private static final int MAX_DAYS_AHEAD = 365;
    private static final int MAX_RUNS_PER_REQUEST = 90;

    private final TransactionManager transactionManager;
    private final ScheduleDao scheduleDao;
    private final RouteDao routeDao;
    private final TravelClassDao travelClassDao;
    private final BookingDao bookingDao;
    private final ReferenceDataLookup lookup;
    private final AuditService auditService;
    private final Clock clock;

    public ScheduleService(TransactionManager transactionManager, ScheduleDao scheduleDao, RouteDao routeDao,
                           TravelClassDao travelClassDao, BookingDao bookingDao, ReferenceDataLookup lookup,
                           AuditService auditService, Clock clock) {
        this.transactionManager = transactionManager;
        this.scheduleDao = scheduleDao;
        this.routeDao = routeDao;
        this.travelClassDao = travelClassDao;
        this.bookingDao = bookingDao;
        this.lookup = lookup;
        this.auditService = auditService;
        this.clock = clock;
    }

    public List<ScheduleSummary> listSchedules(String trainNumber) {
        return transactionManager.withConnection(connection ->
                scheduleDao.findSummariesByTrain(connection, lookup.requireTrain(connection, trainNumber).trainId()));
    }

    public List<ScheduleSummary> listUpcomingSchedules() {
        return transactionManager.withConnection(connection ->
                scheduleDao.findSummariesFrom(connection, LocalDate.now(clock)));
    }

    /**
     * Adds a run for every date in the range (inclusive) and returns how many were
     * created. Dates that already have a run are skipped.
     */
    public int addSchedules(UserSession admin, String trainNumber, LocalDate firstDate, LocalDate lastDate) {
        validateDateRange(firstDate, lastDate);
        return transactionManager.inTransaction(connection -> {
            Train train = lookup.requireTrain(connection, trainNumber);
            RouteStop origin = requireBookableTrain(connection, train);
            int created = 0;
            for (LocalDate date = firstDate; !date.isAfter(lastDate); date = date.plusDays(1)) {
                if (createRunIfMissing(connection, admin, train, origin, date)) {
                    created++;
                }
            }
            return created;
        });
    }

    /** Soft delete of a run that has no active bookings. */
    public void cancelSchedule(UserSession admin, int scheduleId) {
        transactionManager.runInTransaction(connection -> {
            TrainSchedule schedule = scheduleDao.findByIdForUpdate(connection, scheduleId)
                    .orElseThrow(() -> new ValidationException("No train run with schedule id " + scheduleId + "."));
            if (bookingDao.existsActiveForSchedule(connection, scheduleId)) {
                throw new BusinessRuleException("This run has active bookings and cannot be cancelled.");
            }
            scheduleDao.deactivate(connection, schedule.scheduleId());
            auditService.record(connection, admin, new AuditEvent("SCHEDULE_CANCELLED", "TrainSchedule",
                    String.valueOf(scheduleId), "Run of " + schedule.originDepartureDate()));
        });
    }

    private void validateDateRange(LocalDate firstDate, LocalDate lastDate) {
        LocalDate today = LocalDate.now(clock);
        if (firstDate.isBefore(today)) {
            throw new ValidationException("Runs cannot be added for past dates.");
        }
        if (lastDate.isBefore(firstDate)) {
            throw new ValidationException("The last date must not be before the first date.");
        }
        if (lastDate.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw new ValidationException("Runs can be added at most " + MAX_DAYS_AHEAD + " days ahead.");
        }
        if (ChronoUnit.DAYS.between(firstDate, lastDate) >= MAX_RUNS_PER_REQUEST) {
            throw new ValidationException("At most " + MAX_RUNS_PER_REQUEST + " runs can be added at once.");
        }
    }

    /** A train can run only if it is active, has a route of 2+ stops and a class with seats. */
    private RouteStop requireBookableTrain(Connection connection, Train train) throws SQLException {
        if (!train.active()) {
            throw new BusinessRuleException("Train " + train.trainNumber() + " is inactive.");
        }
        List<RouteStop> stops = routeDao.findStops(connection, train.trainId());
        if (stops.size() < 2) {
            throw new BusinessRuleException("Train " + train.trainNumber() + " needs a route with at least 2 stops.");
        }
        boolean hasSeats = travelClassDao.findByTrain(connection, train.trainId()).stream()
                .anyMatch(travelClass -> travelClass.active() && travelClass.seatCount() > 0);
        if (!hasSeats) {
            throw new BusinessRuleException("Train " + train.trainNumber() + " needs an active class with seats.");
        }
        return stops.get(0);
    }

    private boolean createRunIfMissing(Connection connection, UserSession admin, Train train, RouteStop origin,
                                       LocalDate date) throws SQLException {
        boolean departed = !origin.departureFor(date).isAfter(LocalDateTime.now(clock));
        if (departed || scheduleDao.findByTrainAndDate(connection, train.trainId(), date).isPresent()) {
            return false;
        }
        int scheduleId = scheduleDao.insert(connection, train.trainId(), date);
        auditService.record(connection, admin, new AuditEvent("SCHEDULE_ADDED", "TrainSchedule",
                String.valueOf(scheduleId), train.trainNumber() + " departing " + date));
        return true;
    }
}

package com.railway.service;

import com.railway.dao.BookingDao;
import com.railway.dao.RouteDao;
import com.railway.db.TransactionManager;
import com.railway.exception.BusinessRuleException;
import com.railway.exception.ValidationException;
import com.railway.model.NewRouteStop;
import com.railway.model.RouteStop;
import com.railway.model.Station;
import com.railway.model.Train;
import com.railway.model.UserSession;
import com.railway.service.validation.InputValidator;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Builds a train's route one stop at a time. Stops are appended in order, so stop
 * sequences stay 1..N without gaps, which the per-hop seat model depends on.
 * A route is frozen once the train has any booking.
 */
public class RouteService {

    private static final int MINUTES_PER_DAY = 24 * 60;
    private static final int MAX_DAY_OFFSET = 7;

    private final TransactionManager transactionManager;
    private final RouteDao routeDao;
    private final BookingDao bookingDao;
    private final ReferenceDataLookup lookup;
    private final AuditService auditService;

    public RouteService(TransactionManager transactionManager, RouteDao routeDao, BookingDao bookingDao,
                        ReferenceDataLookup lookup, AuditService auditService) {
        this.transactionManager = transactionManager;
        this.routeDao = routeDao;
        this.bookingDao = bookingDao;
        this.lookup = lookup;
        this.auditService = auditService;
    }

    public List<RouteStop> listStops(String trainNumber) {
        return transactionManager.withConnection(connection ->
                routeDao.findStops(connection, lookup.requireTrain(connection, trainNumber).trainId()));
    }

    /** Returns the current final stop, if the route has any stops. */
    public Optional<RouteStop> finalStop(String trainNumber) {
        List<RouteStop> stops = listStops(trainNumber);
        return stops.isEmpty() ? Optional.empty() : Optional.of(stops.get(stops.size() - 1));
    }

    public void addStop(UserSession admin, NewRouteStop request) {
        String stationCode = InputValidator.stationCode(request.stationCode());
        InputValidator.inRange(request.dayOffset(), 0, MAX_DAY_OFFSET, "Day offset");
        transactionManager.runInTransaction(connection -> {
            Train train = lookup.requireTrain(connection, request.trainNumber());
            requireNoBookings(connection, train);
            Station station = lookup.requireActiveStation(connection, stationCode);
            List<RouteStop> stops = routeDao.findStops(connection, train.trainId());
            requireStationNotOnRoute(stops, station);
            RouteStop newStop = toRouteStop(train, station, stops.size() + 1, request);
            if (stops.isEmpty()) {
                validateOrigin(newStop);
            } else {
                RouteStop previous = withDepartureSet(connection, stops.get(stops.size() - 1), request);
                validateFollowingStop(previous, newStop);
            }
            routeDao.insert(connection, newStop);
            audit(connection, admin, "ROUTE_STOP_ADDED", train,
                    "Stop " + newStop.stopSequence() + ": " + station.displayName());
        });
    }

    public void removeLastStop(UserSession admin, String trainNumber) {
        transactionManager.runInTransaction(connection -> {
            Train train = lookup.requireTrain(connection, trainNumber);
            requireNoBookings(connection, train);
            List<RouteStop> stops = routeDao.findStops(connection, train.trainId());
            if (stops.isEmpty()) {
                throw new BusinessRuleException("Train " + trainNumber + " has no route stops.");
            }
            RouteStop last = stops.get(stops.size() - 1);
            routeDao.delete(connection, last.routeId());
            if (stops.size() > 2) {
                clearDeparture(connection, stops.get(stops.size() - 2));
            }
            audit(connection, admin, "ROUTE_STOP_REMOVED", train, "Removed stop " + last.stopSequence()
                    + ": " + last.stationCode());
        });
    }

    private void requireNoBookings(Connection connection, Train train) throws SQLException {
        if (bookingDao.existsForTrain(connection, train.trainId())) {
            throw new BusinessRuleException("Train " + train.trainNumber()
                    + " already has bookings, so its route can no longer be changed.");
        }
    }

    private void requireStationNotOnRoute(List<RouteStop> stops, Station station) {
        boolean alreadyOnRoute = stops.stream().anyMatch(stop -> stop.stationId() == station.stationId());
        if (alreadyOnRoute) {
            throw new ValidationException(station.displayName() + " is already on this route.");
        }
    }

    private RouteStop toRouteStop(Train train, Station station, int sequence, NewRouteStop request) {
        return new RouteStop(0, train.trainId(), station.stationId(), station.code(), station.name(), sequence,
                request.distanceFromOriginKm(), request.arrivalTime(), request.departureTime(), request.dayOffset());
    }

    private void validateOrigin(RouteStop origin) {
        if (origin.distanceFromOriginKm() != 0) {
            throw new ValidationException("The first stop is the origin, so its distance must be 0 km.");
        }
        if (origin.dayOffset() != 0) {
            throw new ValidationException("The origin's day offset must be 0.");
        }
        if (origin.arrivalTime().isPresent() || origin.departureTime().isEmpty()) {
            throw new ValidationException("The origin needs a departure time and no arrival time.");
        }
    }

    /** Gives the old final stop a departure time when a stop is appended after it. */
    private RouteStop withDepartureSet(Connection connection, RouteStop previous, NewRouteStop request)
            throws SQLException {
        if (previous.departureTime().isPresent()) {
            return previous;
        }
        LocalTime departure = request.previousStopDeparture().orElseThrow(() -> new ValidationException(
                "Enter the departure time from " + previous.stationCode() + " before adding the next stop."));
        RouteStop updated = new RouteStop(previous.routeId(), previous.trainId(), previous.stationId(),
                previous.stationCode(), previous.stationName(), previous.stopSequence(),
                previous.distanceFromOriginKm(), previous.arrivalTime(), Optional.of(departure), previous.dayOffset());
        validateHalt(updated);
        routeDao.updateDepartureTime(connection, updated);
        return updated;
    }

    /** The stop before a removed final stop becomes the final stop again, so it has no departure. */
    private void clearDeparture(Connection connection, RouteStop newFinalStop) throws SQLException {
        routeDao.updateDepartureTime(connection, new RouteStop(newFinalStop.routeId(), newFinalStop.trainId(),
                newFinalStop.stationId(), newFinalStop.stationCode(), newFinalStop.stationName(),
                newFinalStop.stopSequence(), newFinalStop.distanceFromOriginKm(), newFinalStop.arrivalTime(),
                Optional.empty(), newFinalStop.dayOffset()));
    }

    private void validateFollowingStop(RouteStop previous, RouteStop next) {
        if (next.distanceFromOriginKm() <= previous.distanceFromOriginKm()) {
            throw new ValidationException("Distance must be greater than " + previous.distanceFromOriginKm()
                    + " km (the previous stop).");
        }
        LocalTime arrival = next.arrivalTime().orElseThrow(() ->
                new ValidationException("Every stop after the origin needs an arrival time."));
        int previousDeparture = minutesFromOriginDay(previous.dayOffset(), previous.departureTime().orElseThrow());
        if (minutesFromOriginDay(next.dayOffset(), arrival) <= previousDeparture) {
            throw new ValidationException("Arrival must be after the departure from " + previous.stationCode()
                    + ". If the train arrives after midnight, increase the day offset.");
        }
        validateHalt(next);
    }

    /** A halt cannot span midnight: departure must not be before arrival on the same day offset. */
    private void validateHalt(RouteStop stop) {
        if (stop.arrivalTime().isPresent() && stop.departureTime().isPresent()
                && stop.departureTime().get().isBefore(stop.arrivalTime().get())) {
            throw new ValidationException("Departure from " + stop.stationCode()
                    + " cannot be earlier than the arrival there.");
        }
    }

    private int minutesFromOriginDay(int dayOffset, LocalTime time) {
        return dayOffset * MINUTES_PER_DAY + time.getHour() * 60 + time.getMinute();
    }

    private void audit(Connection connection, UserSession admin, String action, Train train, String details)
            throws SQLException {
        auditService.record(connection, admin, new AuditEvent(action, "TrainRoute", train.trainNumber(), details));
    }
}

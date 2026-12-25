package com.railway.service;

import com.railway.config.AppConfig;
import com.railway.dao.BookingDao;
import com.railway.dao.FareRuleDao;
import com.railway.dao.PaymentDao;
import com.railway.dao.RouteDao;
import com.railway.dao.ScheduleDao;
import com.railway.dao.SeatReservationDao;
import com.railway.dao.TravelClassDao;
import com.railway.dao.TravellerDao;
import com.railway.db.TransactionManager;
import com.railway.exception.BusinessRuleException;
import com.railway.exception.EntityNotFoundException;
import com.railway.exception.ValidationException;
import com.railway.model.Booking;
import com.railway.model.BookingDetails;
import com.railway.model.BookingRequest;
import com.railway.model.FareBreakdown;
import com.railway.model.JourneySegment;
import com.railway.model.RouteStop;
import com.railway.model.Seat;
import com.railway.model.Train;
import com.railway.model.TrainSchedule;
import com.railway.model.TravelClass;
import com.railway.model.TravellerDetails;
import com.railway.model.UserSession;
import com.railway.model.enums.BookingStatus;
import com.railway.service.validation.InputValidator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * Creates bookings. The whole booking (PNR, travellers, seat reservations,
 * waiting-list entries and payment) is one transaction: it either all
 * succeeds or nothing is saved.
 */
public class BookingService {

    private static final int MAX_PNR_ATTEMPTS = 5;

    private final TransactionManager transactionManager;
    private final ScheduleDao scheduleDao;
    private final RouteDao routeDao;
    private final TravelClassDao travelClassDao;
    private final FareRuleDao fareRuleDao;
    private final BookingDao bookingDao;
    private final TravellerDao travellerDao;
    private final SeatReservationDao seatReservationDao;
    private final PaymentDao paymentDao;
    private final ReferenceDataLookup lookup;
    private final SeatAllocator seatAllocator;
    private final WaitlistManager waitlistManager;
    private final BookingStatusUpdater bookingStatusUpdater;
    private final BookingQueryService bookingQueryService;
    private final FareCalculator fareCalculator;
    private final PnrGenerator pnrGenerator;
    private final AuditService auditService;
    private final AppConfig config;
    private final Clock clock;

    /** Collaborators grouped so the constructor stays readable. */
    public record Dependencies(TransactionManager transactionManager, ScheduleDao scheduleDao, RouteDao routeDao,
                               TravelClassDao travelClassDao, FareRuleDao fareRuleDao, BookingDao bookingDao,
                               TravellerDao travellerDao, SeatReservationDao seatReservationDao,
                               PaymentDao paymentDao, ReferenceDataLookup lookup, SeatAllocator seatAllocator,
                               WaitlistManager waitlistManager, BookingStatusUpdater bookingStatusUpdater,
                               BookingQueryService bookingQueryService, FareCalculator fareCalculator,
                               PnrGenerator pnrGenerator, AuditService auditService, AppConfig config,
                               Clock clock) {
    }

    public BookingService(Dependencies dependencies) {
        this.transactionManager = dependencies.transactionManager();
        this.scheduleDao = dependencies.scheduleDao();
        this.routeDao = dependencies.routeDao();
        this.travelClassDao = dependencies.travelClassDao();
        this.fareRuleDao = dependencies.fareRuleDao();
        this.bookingDao = dependencies.bookingDao();
        this.travellerDao = dependencies.travellerDao();
        this.seatReservationDao = dependencies.seatReservationDao();
        this.paymentDao = dependencies.paymentDao();
        this.lookup = dependencies.lookup();
        this.seatAllocator = dependencies.seatAllocator();
        this.waitlistManager = dependencies.waitlistManager();
        this.bookingStatusUpdater = dependencies.bookingStatusUpdater();
        this.bookingQueryService = dependencies.bookingQueryService();
        this.fareCalculator = dependencies.fareCalculator();
        this.pnrGenerator = dependencies.pnrGenerator();
        this.auditService = dependencies.auditService();
        this.config = dependencies.config();
        this.clock = dependencies.clock();
    }

    /** Everything about the requested journey that the booking steps need. */
    private record JourneyContext(TrainSchedule schedule, Train train, TravelClass travelClass,
                                  JourneySegment segment, LocalDateTime departure, FareBreakdown fare) {
    }

    /**
     * Books the travellers. Seats are given in coach/seat order while they last; the
     * remaining travellers go on the waiting list. If the waiting list cannot take
     * them all, the whole booking is rejected.
     */
    public BookingDetails book(UserSession passenger, BookingRequest request) {
        List<TravellerDetails> travellers = validatedTravellers(request.travellers());
        return transactionManager.inTransaction(connection -> {
            JourneyContext journey = loadBookableJourney(connection, request);
            int bookingId = insertBooking(connection, passenger, request, journey, travellers.size());
            List<TravellerDetails> withoutSeat = allocateSeats(connection, bookingId, journey, travellers);
            addToWaitlist(connection, bookingId, journey, withoutSeat);
            BookingStatus status = bookingStatusUpdater.refresh(connection, bookingId);
            paymentDao.insertPayment(connection, bookingId, totalFare(journey, travellers.size()));
            BookingDetails details = bookingQueryService.loadDetails(connection, bookingId);
            auditService.record(connection, passenger, new AuditEvent("BOOKING_CREATED", "Booking", details.pnr(),
                    travellers.size() + " traveller(s), " + withoutSeat.size() + " waitlisted, status " + status));
            return details;
        });
    }

    private List<TravellerDetails> validatedTravellers(List<TravellerDetails> travellers) {
        int maxTravellers = config.getMaxPassengersPerBooking();
        if (travellers.isEmpty() || travellers.size() > maxTravellers) {
            throw new ValidationException("A booking must have between 1 and " + maxTravellers + " travellers.");
        }
        return travellers.stream()
                .map(traveller -> new TravellerDetails(InputValidator.personName(traveller.name()),
                        InputValidator.travellerAge(traveller.age()), traveller.gender()))
                .toList();
    }

    private JourneyContext loadBookableJourney(Connection connection, BookingRequest request) throws SQLException {
        TrainSchedule schedule = scheduleDao.findByIdHoldingSharedLock(connection, request.scheduleId())
                .orElseThrow(() -> new EntityNotFoundException("The selected train run no longer exists."));
        requireOpen(schedule);
        Train train = lookup.requireTrain(connection, schedule.trainId());
        if (!train.active()) {
            throw new BusinessRuleException("Train " + train.trainNumber() + " is not in service.");
        }
        TravelClass travelClass = requireActiveClass(connection, train, request.travelClassId());
        List<RouteStop> stops = routeDao.findStops(connection, train.trainId());
        RouteStop source = requireStop(connection, stops, request.sourceStationId());
        RouteStop destination = requireStop(connection, stops, request.destinationStationId());
        JourneySegment segment = new JourneySegment(source.stopSequence(), destination.stopSequence());
        LocalDateTime departure = source.departureFor(schedule.originDepartureDate());
        requireWithinBookingWindow(departure, source);
        FareBreakdown fare = fareFor(connection, travelClass, destination.distanceFromOriginKm() - source.distanceFromOriginKm());
        return new JourneyContext(schedule, train, travelClass, segment, departure, fare);
    }

    private void requireOpen(TrainSchedule schedule) {
        if (!schedule.isOpenForBooking()) {
            throw new BusinessRuleException("Bookings are closed for this run (status: " + schedule.status() + ").");
        }
    }

    private TravelClass requireActiveClass(Connection connection, Train train, int travelClassId) throws SQLException {
        TravelClass travelClass = travelClassDao.findById(connection, travelClassId)
                .filter(found -> found.trainId() == train.trainId())
                .orElseThrow(() -> new EntityNotFoundException("The selected class is not offered on this train."));
        if (!travelClass.active()) {
            throw new BusinessRuleException("Class " + travelClass.classCode() + " is no longer offered on this train.");
        }
        return travelClass;
    }

    private RouteStop requireStop(Connection connection, List<RouteStop> stops, int stationId) throws SQLException {
        lookup.requireActiveStation(connection, stationId);
        return stops.stream()
                .filter(stop -> stop.stationId() == stationId)
                .findFirst()
                .orElseThrow(() -> new ValidationException("This train does not stop at the selected station."));
    }

    private void requireWithinBookingWindow(LocalDateTime departure, RouteStop source) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (!departure.isAfter(now)) {
            throw new BusinessRuleException("The train has already left " + source.stationCode() + ".");
        }
        LocalDate lastBookableDate = now.toLocalDate().plusDays(config.getBookingAdvanceDays());
        if (departure.toLocalDate().isAfter(lastBookableDate)) {
            throw new BusinessRuleException("Bookings open only " + config.getBookingAdvanceDays()
                    + " days before the journey.");
        }
    }

    private FareBreakdown fareFor(Connection connection, TravelClass travelClass, int distanceKm) throws SQLException {
        return fareRuleDao.findByClassCode(connection, travelClass.classCode())
                .map(rule -> fareCalculator.calculate(rule, distanceKm))
                .orElseThrow(() -> new BusinessRuleException("No fare rule is configured for class "
                        + travelClass.classCode() + "."));
    }

    /** Inserts the booking row, generating a new PNR if the random one is already in use. */
    private int insertBooking(Connection connection, UserSession passenger, BookingRequest request,
                              JourneyContext journey, int travellerCount) throws SQLException {
        for (int attempt = 1; attempt <= MAX_PNR_ATTEMPTS; attempt++) {
            Booking draft = new Booking(0, pnrGenerator.nextPnr(), passenger.userId(), journey.schedule().scheduleId(),
                    journey.travelClass().travelClassId(), request.sourceStationId(), request.destinationStationId(),
                    journey.departure().toLocalDate(), LocalDateTime.now(clock),
                    totalFare(journey, travellerCount), BookingStatus.WAITLISTED);
            Optional<Integer> bookingId = bookingDao.insert(connection, draft);
            if (bookingId.isPresent()) {
                return bookingId.get();
            }
        }
        throw new BusinessRuleException("Could not generate a unique PNR. Please try again.");
    }

    /** Gives seats to travellers in order while free seats last; returns those left without a seat. */
    private List<TravellerDetails> allocateSeats(Connection connection, int bookingId, JourneyContext journey,
                                                 List<TravellerDetails> travellers) throws SQLException {
        int scheduleId = journey.schedule().scheduleId();
        Deque<Seat> freeSeats = new ArrayDeque<>(seatReservationDao.findFreeSeats(connection, scheduleId,
                journey.travelClass().travelClassId(), journey.segment()));
        List<TravellerDetails> withoutSeat = new ArrayList<>();
        for (TravellerDetails traveller : travellers) {
            Optional<Seat> seat = seatAllocator.claimFirstFree(connection, freeSeats, candidate -> {
                int travellerId = travellerDao.insertConfirmed(connection, bookingId, traveller,
                        candidate.seatId(), journey.fare().total());
                seatReservationDao.reserve(connection, scheduleId, candidate.seatId(), journey.segment(), travellerId);
            });
            if (seat.isEmpty()) {
                withoutSeat.add(traveller);
            }
        }
        return withoutSeat;
    }

    private void addToWaitlist(Connection connection, int bookingId, JourneyContext journey,
                               List<TravellerDetails> travellers) throws SQLException {
        if (travellers.isEmpty()) {
            return;
        }
        int scheduleId = journey.schedule().scheduleId();
        int travelClassId = journey.travelClass().travelClassId();
        waitlistManager.lock(connection, scheduleId, travelClassId);
        int currentLength = waitlistManager.currentLength(connection, scheduleId, travelClassId);
        int placesLeft = journey.travelClass().waitlistLimit() - currentLength;
        if (travellers.size() > placesLeft) {
            throw new BusinessRuleException("Not enough seats: " + travellers.size() + " traveller(s) need a waiting-list "
                    + "place but only " + Math.max(0, placesLeft) + " remain. The booking was not made.");
        }
        int nextNumber = currentLength + 1;
        for (TravellerDetails traveller : travellers) {
            travellerDao.insertWaitlisted(connection, bookingId, traveller, nextNumber++, journey.fare().total());
        }
    }

    private BigDecimal totalFare(JourneyContext journey, int travellerCount) {
        return journey.fare().total().multiply(BigDecimal.valueOf(travellerCount));
    }
}

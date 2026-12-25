package com.railway;

import com.railway.config.AppConfig;
import com.railway.dao.AuditLogDao;
import com.railway.dao.BookingDao;
import com.railway.dao.CancellationRuleDao;
import com.railway.dao.FareRuleDao;
import com.railway.dao.LockDao;
import com.railway.dao.PassengerDao;
import com.railway.dao.PaymentDao;
import com.railway.dao.ReportDao;
import com.railway.dao.RouteDao;
import com.railway.dao.ScheduleDao;
import com.railway.dao.SeatDao;
import com.railway.dao.SeatReservationDao;
import com.railway.dao.StationDao;
import com.railway.dao.TrainDao;
import com.railway.dao.TrainSearchDao;
import com.railway.dao.TravelClassDao;
import com.railway.dao.TravellerDao;
import com.railway.dao.UserDao;
import com.railway.db.TransactionManager;
import com.railway.service.AuditService;
import com.railway.service.AuthService;
import com.railway.service.BookingQueryService;
import com.railway.service.BookingService;
import com.railway.service.BookingStatusResolver;
import com.railway.service.BookingStatusUpdater;
import com.railway.service.CancellationPolicy;
import com.railway.service.CancellationService;
import com.railway.service.ChartService;
import com.railway.service.FareCalculator;
import com.railway.service.PnrGenerator;
import com.railway.service.PricingRulesService;
import com.railway.service.ProfileService;
import com.railway.service.ReferenceDataLookup;
import com.railway.service.ReportService;
import com.railway.service.RouteService;
import com.railway.service.ScheduleService;
import com.railway.service.SeatAllocator;
import com.railway.service.StationService;
import com.railway.service.TrainSearchService;
import com.railway.service.TrainService;
import com.railway.service.WaitlistManager;
import com.railway.service.security.PasswordHasher;

import java.time.Clock;

/**
 * Creates every DAO and service once and wires them together. Used by
 * {@link RailwayApplication} and by integration tests, so the wiring exists in one place.
 */
public record ServiceRegistry(AuthService auth, ProfileService profile, StationService stations, TrainService trains,
                              RouteService routes, ScheduleService schedules, PricingRulesService pricingRules,
                              TrainSearchService search, BookingService booking, BookingQueryService bookingQuery,
                              CancellationService cancellation, ChartService chart, ReportService reports) {

    /** Every DAO, created once. */
    private record Daos(UserDao users, PassengerDao passengers, StationDao stations, TrainDao trains,
                        TravelClassDao travelClasses, SeatDao seats, RouteDao routes, ScheduleDao schedules,
                        FareRuleDao fareRules, CancellationRuleDao cancellationRules, BookingDao bookings,
                        TravellerDao travellers, SeatReservationDao seatReservations, PaymentDao payments,
                        AuditLogDao auditLogs, TrainSearchDao trainSearch, ReportDao reports, LockDao locks) {

        static Daos create() {
            return new Daos(new UserDao(), new PassengerDao(), new StationDao(), new TrainDao(), new TravelClassDao(),
                    new SeatDao(), new RouteDao(), new ScheduleDao(), new FareRuleDao(), new CancellationRuleDao(),
                    new BookingDao(), new TravellerDao(), new SeatReservationDao(), new PaymentDao(), new AuditLogDao(),
                    new TrainSearchDao(), new ReportDao(), new LockDao());
        }
    }

    /** Creates every service with its collaborators. */
    public static ServiceRegistry create(AppConfig config, TransactionManager tx, Clock clock) {
        Daos daos = Daos.create();
        AuditService audit = new AuditService(daos.auditLogs(), tx);
        ReferenceDataLookup lookup = new ReferenceDataLookup(daos.trains(), daos.stations(), daos.travelClasses(),
                daos.schedules());
        FareCalculator fareCalculator = new FareCalculator();
        SeatAllocator seatAllocator = new SeatAllocator();
        BookingStatusUpdater statusUpdater = new BookingStatusUpdater(daos.travellers(), daos.bookings(),
                new BookingStatusResolver());
        WaitlistManager waitlist = new WaitlistManager(daos.locks(), daos.travellers(), daos.seatReservations(),
                daos.payments(), seatAllocator, statusUpdater, clock);
        BookingQueryService bookingQuery = new BookingQueryService(tx, daos.bookings(), daos.travellers(), daos.payments());
        BookingService booking = new BookingService(new BookingService.Dependencies(tx, daos.schedules(), daos.routes(),
                daos.travelClasses(), daos.fareRules(), daos.bookings(), daos.travellers(), daos.seatReservations(),
                daos.payments(), lookup, seatAllocator, waitlist, statusUpdater, bookingQuery, fareCalculator,
                new PnrGenerator(), audit, config, clock));
        CancellationService cancellation = new CancellationService(new CancellationService.Dependencies(tx,
                daos.schedules(), daos.travellers(), daos.seatReservations(), daos.payments(), daos.cancellationRules(),
                bookingQuery, waitlist, statusUpdater, new CancellationPolicy(), audit, clock));
        return new ServiceRegistry(
                new AuthService(tx, daos.users(), daos.passengers(), new PasswordHasher(), audit, clock),
                new ProfileService(tx, daos.passengers(), audit, clock),
                new StationService(tx, daos.stations(), lookup, audit),
                new TrainService(tx, daos.trains(), daos.travelClasses(), daos.seats(), daos.fareRules(), lookup, audit),
                new RouteService(tx, daos.routes(), daos.bookings(), lookup, audit),
                new ScheduleService(tx, daos.schedules(), daos.routes(), daos.travelClasses(), daos.bookings(), lookup,
                        audit, clock),
                new PricingRulesService(tx, daos.fareRules(), daos.cancellationRules(), audit),
                new TrainSearchService(tx, daos.trainSearch(), daos.fareRules(), lookup, fareCalculator, config, clock),
                booking,
                bookingQuery,
                cancellation,
                new ChartService(tx, daos.schedules(), daos.travelClasses(), waitlist, audit, clock),
                new ReportService(tx, daos.reports(), lookup, audit));
    }
}

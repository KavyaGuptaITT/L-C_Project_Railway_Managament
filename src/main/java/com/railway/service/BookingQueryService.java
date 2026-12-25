package com.railway.service;

import com.railway.dao.BookingDao;
import com.railway.dao.PaymentDao;
import com.railway.dao.TravellerDao;
import com.railway.db.TransactionManager;
import com.railway.exception.EntityNotFoundException;
import com.railway.model.BookingDetails;
import com.railway.model.BookingJourney;
import com.railway.model.BookingListItem;
import com.railway.model.UserSession;
import com.railway.service.validation.InputValidator;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Read-only booking views: PNR status, booking history and per-run booking lists. */
public class BookingQueryService {

    private final TransactionManager transactionManager;
    private final BookingDao bookingDao;
    private final TravellerDao travellerDao;
    private final PaymentDao paymentDao;

    public BookingQueryService(TransactionManager transactionManager, BookingDao bookingDao,
                               TravellerDao travellerDao, PaymentDao paymentDao) {
        this.transactionManager = transactionManager;
        this.bookingDao = bookingDao;
        this.travellerDao = travellerDao;
        this.paymentDao = paymentDao;
    }

    /** Passengers see only their own bookings; administrators can see any booking. */
    public BookingDetails getByPnr(UserSession session, String pnr) {
        String validPnr = InputValidator.pnr(pnr);
        return transactionManager.withConnection(connection ->
                loadDetails(connection, requireVisibleJourney(connection, session, validPnr)));
    }

    public List<BookingJourney> history(UserSession passenger) {
        return transactionManager.withConnection(connection -> bookingDao.findJourneysByUser(connection, passenger.userId()));
    }

    public List<BookingListItem> bookingsForSchedule(int scheduleId) {
        return transactionManager.withConnection(connection -> bookingDao.findListBySchedule(connection, scheduleId));
    }

    BookingDetails loadDetails(Connection connection, int bookingId) throws SQLException {
        BookingJourney journey = bookingDao.findJourneyById(connection, bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Booking " + bookingId + " was not found."));
        return loadDetails(connection, journey);
    }

    BookingJourney requireOwnJourney(Connection connection, UserSession passenger, String pnr) throws SQLException {
        BookingJourney journey = requireVisibleJourney(connection, passenger, pnr);
        if (journey.booking().userId() != passenger.userId()) {
            throw notFound(pnr);
        }
        return journey;
    }

    private BookingJourney requireVisibleJourney(Connection connection, UserSession session, String pnr)
            throws SQLException {
        BookingJourney journey = bookingDao.findJourneyByPnr(connection, pnr).orElseThrow(() -> notFound(pnr));
        boolean visible = session.isAdmin() || journey.booking().userId() == session.userId();
        if (!visible) {
            throw notFound(pnr);
        }
        return journey;
    }

    private BookingDetails loadDetails(Connection connection, BookingJourney journey) throws SQLException {
        int bookingId = journey.booking().bookingId();
        return new BookingDetails(journey, travellerDao.findByBooking(connection, bookingId),
                paymentDao.findByBooking(connection, bookingId));
    }

    /** The same message is used for unknown PNRs and other users' PNRs, so PNRs cannot be probed. */
    private EntityNotFoundException notFound(String pnr) {
        return new EntityNotFoundException("No booking found with PNR " + pnr + ".");
    }
}

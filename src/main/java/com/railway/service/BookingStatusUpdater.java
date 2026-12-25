package com.railway.service;

import com.railway.dao.BookingDao;
import com.railway.dao.TravellerDao;
import com.railway.model.Traveller;
import com.railway.model.enums.BookingStatus;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Recalculates and saves a booking's overall status after its travellers change. */
public class BookingStatusUpdater {

    private final TravellerDao travellerDao;
    private final BookingDao bookingDao;
    private final BookingStatusResolver resolver;

    public BookingStatusUpdater(TravellerDao travellerDao, BookingDao bookingDao, BookingStatusResolver resolver) {
        this.travellerDao = travellerDao;
        this.bookingDao = bookingDao;
        this.resolver = resolver;
    }

    public BookingStatus refresh(Connection connection, int bookingId) throws SQLException {
        List<Traveller> travellers = travellerDao.findByBooking(connection, bookingId);
        BookingStatus status = resolver.resolve(travellers.stream().map(Traveller::status).toList());
        bookingDao.updateStatus(connection, bookingId, status);
        return status;
    }
}

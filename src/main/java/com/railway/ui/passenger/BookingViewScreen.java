package com.railway.ui.passenger;

import com.railway.model.UserSession;
import com.railway.service.BookingQueryService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.BookingPrinter;
import com.railway.ui.Prompter;

/** PNR Status and Booking History. */
public class BookingViewScreen {

    private final Prompter prompter;
    private final BookingQueryService queryService;
    private final BookingPrinter printer;

    public BookingViewScreen(Prompter prompter, BookingQueryService queryService, BookingPrinter printer) {
        this.prompter = prompter;
        this.queryService = queryService;
        this.printer = printer;
    }

    public void showPnrStatus(UserSession session) {
        String pnr = prompter.text("PNR", InputValidator::pnr);
        printer.printDetails(queryService.getByPnr(session, pnr));
    }

    public void showHistory(UserSession passenger) {
        printer.printHistory(queryService.history(passenger));
    }
}

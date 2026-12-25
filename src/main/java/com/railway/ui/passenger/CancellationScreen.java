package com.railway.ui.passenger;

import com.railway.exception.ValidationException;
import com.railway.model.BookingDetails;
import com.railway.model.Traveller;
import com.railway.model.UserSession;
import com.railway.service.BookingQueryService;
import com.railway.service.CancellationService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.BookingPrinter;
import com.railway.ui.OperationCancelledException;
import com.railway.ui.Prompter;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Cancel Ticket: cancel a whole booking or selected travellers. */
public class CancellationScreen {

    private static final int WHOLE_BOOKING = 1;

    private final Prompter prompter;
    private final BookingQueryService queryService;
    private final CancellationService cancellationService;
    private final BookingPrinter printer;

    public CancellationScreen(Prompter prompter, BookingQueryService queryService,
                              CancellationService cancellationService, BookingPrinter printer) {
        this.prompter = prompter;
        this.queryService = queryService;
        this.cancellationService = cancellationService;
        this.printer = printer;
    }

    public void cancelTicket(UserSession passenger) {
        String pnr = prompter.text("PNR to cancel", InputValidator::pnr);
        BookingDetails details = queryService.getByPnr(passenger, pnr);
        printer.printDetails(details);
        List<Traveller> active = details.travellers().stream().filter(traveller -> !traveller.isCancelled()).toList();
        if (active.isEmpty()) {
            throw new OperationCancelledException("Every traveller on this booking is already cancelled.");
        }
        Set<Integer> selectedIds = chooseTravellers(details.travellers(), active);
        if (!prompter.confirm("Cancel " + (selectedIds.isEmpty() ? "all active travellers" : selectedIds.size()
                + " traveller(s)") + "? Cancellation charges apply to confirmed seats")) {
            throw new OperationCancelledException("Cancellation not confirmed.");
        }
        printer.printCancellation(cancellationService.cancel(passenger, pnr, selectedIds));
    }

    /** Empty set = cancel everyone still active. */
    private Set<Integer> chooseTravellers(List<Traveller> all, List<Traveller> active) {
        int choice = prompter.number("1 = cancel the whole booking, 2 = choose travellers", 1, 2);
        if (choice == WHOLE_BOOKING) {
            return Set.of();
        }
        return prompter.ask("Traveller numbers from the table, separated by commas (e.g. 1,3)",
                input -> parseSelection(input, all, active));
    }

    private Set<Integer> parseSelection(String input, List<Traveller> all, List<Traveller> active) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (String part : Arrays.stream(input.split(",")).map(String::trim).toList()) {
            Traveller traveller = travellerAt(part, all);
            if (!active.contains(traveller)) {
                throw new ValidationException("Traveller " + part + " is already cancelled.");
            }
            ids.add(traveller.travellerId());
        }
        return ids;
    }

    private Traveller travellerAt(String position, List<Traveller> all) {
        try {
            int index = Integer.parseInt(position) - 1;
            if (index < 0 || index >= all.size()) {
                throw new ValidationException("There is no traveller number " + position + ".");
            }
            return all.get(index);
        } catch (NumberFormatException e) {
            throw new ValidationException("'" + position + "' is not a traveller number.");
        }
    }
}

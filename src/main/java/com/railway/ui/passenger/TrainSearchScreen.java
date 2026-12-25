package com.railway.ui.passenger;

import com.railway.model.ClassAvailability;
import com.railway.model.TrainSearchResult;
import com.railway.service.TrainSearchService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.OperationCancelledException;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.time.LocalDate;
import java.util.List;

/** Search Trains: route search, results table and class-wise availability. */
public class TrainSearchScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final TrainSearchService searchService;

    public TrainSearchScreen(ConsoleIO io, Prompter prompter, TablePrinter table, TrainSearchService searchService) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.searchService = searchService;
    }

    public void searchTrains() {
        List<TrainSearchResult> results = askAndSearch();
        while (prompter.confirm("Check seat availability for one of these trains?")) {
            TrainSearchResult train = chooseTrain(results);
            printAvailability(searchService.availability(train));
        }
    }

    /** Lets the passenger pick a train and a class; used by the booking flow. */
    JourneySelection selectJourney() {
        TrainSearchResult train = chooseTrain(askAndSearch());
        List<ClassAvailability> classes = searchService.availability(train);
        printAvailability(classes);
        ClassAvailability travelClass = prompter.choose("Select a class:", classes,
                option -> option.classCode() + " " + option.className() + " - " + option.statusText());
        return new JourneySelection(train, travelClass);
    }

    private List<TrainSearchResult> askAndSearch() {
        String source = prompter.text("From station code", InputValidator::stationCode);
        String destination = prompter.text("To station code", InputValidator::stationCode);
        LocalDate journeyDate = prompter.date("Journey date");
        List<TrainSearchResult> results = searchService.search(source, destination, journeyDate);
        if (results.isEmpty()) {
            throw new OperationCancelledException("No trains found from " + source + " to " + destination
                    + " on " + DisplayFormats.date(journeyDate) + ".");
        }
        printResults(results);
        return results;
    }

    private TrainSearchResult chooseTrain(List<TrainSearchResult> results) {
        return prompter.choose("Select a train:", results,
                result -> result.trainNumber() + " " + result.trainName() + " dep " + DisplayFormats.dateTime(result.departure()));
    }

    private void printResults(List<TrainSearchResult> results) {
        table.print(List.of("Train", "Name", "From", "Departs", "To", "Arrives", "Distance"),
                results.stream().map(result -> List.of(result.trainNumber(), result.trainName(),
                        result.sourceCode(), DisplayFormats.dateTime(result.departure()),
                        result.destinationCode(), DisplayFormats.dateTime(result.arrival()),
                        result.distanceKm() + " km")).toList());
    }

    private void printAvailability(List<ClassAvailability> classes) {
        table.print(List.of("Class", "Name", "Seats", "Availability", "WL limit", "Fare/traveller"),
                classes.stream().map(option -> List.of(option.classCode(), option.className(),
                        String.valueOf(option.totalSeats()), option.statusText(),
                        String.valueOf(option.waitlistLimit()), DisplayFormats.money(option.fare().total()))).toList());
    }
}

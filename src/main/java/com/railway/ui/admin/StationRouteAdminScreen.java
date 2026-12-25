package com.railway.ui.admin;

import com.railway.model.NewRouteStop;
import com.railway.model.RouteStop;
import com.railway.model.Station;
import com.railway.model.UserSession;
import com.railway.service.RouteService;
import com.railway.service.StationService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Menu;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/** Manage Stations & Routes. */
public class StationRouteAdminScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final StationService stationService;
    private final RouteService routeService;

    public StationRouteAdminScreen(ConsoleIO io, Prompter prompter, TablePrinter table,
                                   StationService stationService, RouteService routeService) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.stationService = stationService;
        this.routeService = routeService;
    }

    public void open(UserSession admin) {
        new Menu(io, "MANAGE STATIONS & ROUTES", List.of(
                new Menu.Option("List stations", this::listStations),
                new Menu.Option("Add station", () -> addStation(admin)),
                new Menu.Option("Update station", () -> updateStation(admin)),
                new Menu.Option("Deactivate station", () -> setStationActive(admin, false)),
                new Menu.Option("Reactivate station", () -> setStationActive(admin, true)),
                new Menu.Option("View train route", this::viewRoute),
                new Menu.Option("Add stop to a route", () -> addStop(admin)),
                new Menu.Option("Remove last stop of a route", () -> removeLastStop(admin))),
                "Back").run();
    }

    private void listStations() {
        table.print(List.of("Code", "Name", "City", "State", "Active"),
                stationService.listStations().stream().map(station -> List.of(station.code(), station.name(),
                        station.city(), station.state(), station.active() ? "Yes" : "No")).toList());
    }

    private void addStation(UserSession admin) {
        stationService.addStation(admin, askStationDetails("Station code"));
        io.println("Station added.");
    }

    private void updateStation(UserSession admin) {
        stationService.updateStation(admin, askStationDetails("Code of the station to update"));
        io.println("Station updated.");
    }

    private void setStationActive(UserSession admin, boolean active) {
        String code = prompter.text("Station code", InputValidator::stationCode);
        stationService.setStationActive(admin, code, active);
        io.println("Station " + code + (active ? " reactivated." : " deactivated; it no longer appears in searches."));
    }

    private Station askStationDetails(String codeLabel) {
        String code = prompter.text(codeLabel, InputValidator::stationCode);
        String name = prompter.text("Station name", value -> InputValidator.requiredText(value, "Station name", 100));
        String city = prompter.text("City", value -> InputValidator.requiredText(value, "City", 50));
        String state = prompter.text("State", value -> InputValidator.requiredText(value, "State", 50));
        return new Station(0, code, name, city, state, true);
    }

    private void viewRoute() {
        printRoute(routeService.listStops(askTrainNumber()));
    }

    private void addStop(UserSession admin) {
        String trainNumber = askTrainNumber();
        List<RouteStop> stops = routeService.listStops(trainNumber);
        printRoute(stops);
        NewRouteStop request = stops.isEmpty() ? askOrigin(trainNumber) : askNextStop(trainNumber, stops.get(stops.size() - 1));
        routeService.addStop(admin, request);
        io.println("Stop added.");
    }

    private NewRouteStop askOrigin(String trainNumber) {
        io.println("This is the first stop (origin): distance 0 km, day 1, departure time only.");
        String station = prompter.text("Origin station code", InputValidator::stationCode);
        LocalTime departure = prompter.time("Departure time");
        return new NewRouteStop(trainNumber, station, 0, Optional.empty(), Optional.of(departure), 0, Optional.empty());
    }

    private NewRouteStop askNextStop(String trainNumber, RouteStop currentFinal) {
        Optional<LocalTime> previousDeparture = currentFinal.departureTime().isPresent() ? Optional.empty()
                : Optional.of(prompter.time("Departure time from " + currentFinal.stationCode()));
        String station = prompter.text("Next station code", InputValidator::stationCode);
        int distance = prompter.number("Distance from origin in km", currentFinal.distanceFromOriginKm() + 1, 10_000);
        int dayNumber = prompter.number("Day of arrival (1 = day the train leaves its origin)", 1, 8);
        LocalTime arrival = prompter.time("Arrival time");
        Optional<LocalTime> departure = prompter.optionalTime("Departure time (blank if this is the final stop)");
        return new NewRouteStop(trainNumber, station, distance, Optional.of(arrival), departure, dayNumber - 1,
                previousDeparture);
    }

    private void removeLastStop(UserSession admin) {
        String trainNumber = askTrainNumber();
        if (prompter.confirm("Remove the last stop of train " + trainNumber + "?")) {
            routeService.removeLastStop(admin, trainNumber);
            io.println("Last stop removed.");
        }
    }

    private void printRoute(List<RouteStop> stops) {
        table.print(List.of("Seq", "Station", "Km", "Arrives", "Departs", "Day"),
                stops.stream().map(stop -> List.of(String.valueOf(stop.stopSequence()),
                        stop.stationCode() + " " + stop.stationName(), String.valueOf(stop.distanceFromOriginKm()),
                        stop.arrivalTime().map(DisplayFormats.TIME::format).orElse("--"),
                        stop.departureTime().map(DisplayFormats.TIME::format).orElse("--"),
                        String.valueOf(stop.dayOffset() + 1))).toList());
    }

    private String askTrainNumber() {
        return prompter.text("Train number", InputValidator::trainNumber);
    }
}

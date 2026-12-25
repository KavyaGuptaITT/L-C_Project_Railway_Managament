package com.railway.ui.admin;

import com.railway.model.Train;
import com.railway.model.UserSession;
import com.railway.model.enums.TrainType;
import com.railway.service.TrainService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.ConsoleIO;
import com.railway.ui.Menu;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.util.Arrays;
import java.util.List;

/** Manage Trains & Classes, with a link to fare and cancellation rules. */
public class TrainAdminScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final TrainService trainService;
    private final PricingRulesScreen pricingRulesScreen;

    public TrainAdminScreen(ConsoleIO io, Prompter prompter, TablePrinter table, TrainService trainService,
                            PricingRulesScreen pricingRulesScreen) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.trainService = trainService;
        this.pricingRulesScreen = pricingRulesScreen;
    }

    public void open(UserSession admin) {
        new Menu(io, "MANAGE TRAINS & CLASSES", List.of(
                new Menu.Option("List trains", this::listTrains),
                new Menu.Option("Add train", () -> addTrain(admin)),
                new Menu.Option("Update train", () -> updateTrain(admin)),
                new Menu.Option("Deactivate train", () -> setTrainActive(admin, false)),
                new Menu.Option("Reactivate train", () -> setTrainActive(admin, true)),
                new Menu.Option("List classes of a train", this::listClasses),
                new Menu.Option("Add class to a train", () -> addClass(admin)),
                new Menu.Option("Add coach (seats) to a class", () -> addCoach(admin)),
                new Menu.Option("Change waiting-list limit", () -> changeWaitlistLimit(admin)),
                new Menu.Option("Deactivate class", () -> setClassActive(admin, false)),
                new Menu.Option("Reactivate class", () -> setClassActive(admin, true)),
                new Menu.Option("Fare & cancellation rules", () -> pricingRulesScreen.open(admin))),
                "Back").run();
    }

    private void listTrains() {
        table.print(List.of("Number", "Name", "Type", "Active"),
                trainService.listTrains().stream().map(train -> List.of(train.trainNumber(), train.trainName(),
                        train.trainType().name(), train.active() ? "Yes" : "No")).toList());
    }

    private void addTrain(UserSession admin) {
        String number = askTrainNumber();
        String name = prompter.text("Train name", value -> InputValidator.requiredText(value, "Train name", 100));
        trainService.addTrain(admin, new Train(0, number, name, askTrainType(), true));
        io.println("Train " + number + " added. Next: add classes, coaches and the route.");
    }

    private void updateTrain(UserSession admin) {
        String number = askTrainNumber();
        String name = prompter.text("New train name", value -> InputValidator.requiredText(value, "Train name", 100));
        trainService.updateTrain(admin, new Train(0, number, name, askTrainType(), true));
        io.println("Train " + number + " updated.");
    }

    private void setTrainActive(UserSession admin, boolean active) {
        String number = askTrainNumber();
        trainService.setTrainActive(admin, number, active);
        io.println("Train " + number + (active ? " reactivated." : " deactivated. Existing bookings stay valid."));
    }

    private void listClasses() {
        table.print(List.of("Class", "Name", "Seats", "WL limit", "Active"),
                trainService.listClasses(askTrainNumber()).stream().map(travelClass -> List.of(
                        travelClass.classCode(), travelClass.className(), String.valueOf(travelClass.seatCount()),
                        String.valueOf(travelClass.waitlistLimit()), travelClass.active() ? "Yes" : "No")).toList());
    }

    private void addClass(UserSession admin) {
        String number = askTrainNumber();
        String classCode = askClassCode();
        int waitlistLimit = prompter.number("Waiting-list limit", 0, 500);
        trainService.addTravelClass(admin, number, classCode, waitlistLimit);
        io.println("Class " + classCode + " added to " + number + ". Add coaches to give it seats.");
    }

    private void addCoach(UserSession admin) {
        String number = askTrainNumber();
        String classCode = askClassCode();
        String coach = prompter.text("Coach number (e.g. S1, B2)", InputValidator::coachNumber);
        int seats = prompter.number("Number of seats/berths", 1, 100);
        trainService.addCoach(admin, number, classCode, coach, seats);
        io.println("Coach " + coach + " with " + seats + " seats added.");
    }

    private void changeWaitlistLimit(UserSession admin) {
        String number = askTrainNumber();
        String classCode = askClassCode();
        trainService.updateWaitlistLimit(admin, number, classCode, prompter.number("New waiting-list limit", 0, 500));
        io.println("Waiting-list limit updated.");
    }

    private void setClassActive(UserSession admin, boolean active) {
        String number = askTrainNumber();
        String classCode = askClassCode();
        trainService.setTravelClassActive(admin, number, classCode, active);
        io.println("Class " + classCode + (active ? " reactivated." : " deactivated."));
    }

    private String askTrainNumber() {
        return prompter.text("Train number", InputValidator::trainNumber);
    }

    private String askClassCode() {
        return prompter.text("Class code (SL, 3A, 2A, 1A, CC)", InputValidator::classCode);
    }

    private TrainType askTrainType() {
        return prompter.choose("Train type:", Arrays.asList(TrainType.values()), TrainType::name);
    }
}

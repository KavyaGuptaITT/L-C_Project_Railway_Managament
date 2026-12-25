package com.railway.ui.admin;

import com.railway.model.CancellationRule;
import com.railway.model.FareRule;
import com.railway.model.UserSession;
import com.railway.service.PricingRulesService;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Menu;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Fare rules per class and cancellation tiers. */
public class PricingRulesScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final PricingRulesService pricingRulesService;

    public PricingRulesScreen(ConsoleIO io, Prompter prompter, TablePrinter table,
                              PricingRulesService pricingRulesService) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.pricingRulesService = pricingRulesService;
    }

    public void open(UserSession admin) {
        new Menu(io, "FARE & CANCELLATION RULES", List.of(
                new Menu.Option("List fare rules", this::listFareRules),
                new Menu.Option("Update a fare rule", () -> updateFareRule(admin)),
                new Menu.Option("List cancellation tiers", this::listCancellationRules),
                new Menu.Option("Add cancellation tier", () -> addCancellationRule(admin)),
                new Menu.Option("Deactivate cancellation tier", () -> deactivateCancellationRule(admin))),
                "Back").run();
    }

    private void listFareRules() {
        table.print(List.of("Class", "Name", "Rate/km", "Reservation", "Tax %"),
                pricingRulesService.listFareRules().stream().map(rule -> List.of(rule.classCode(), rule.className(),
                        rule.ratePerKm().toPlainString(), DisplayFormats.money(rule.reservationCharge()),
                        rule.taxPercent().toPlainString())).toList());
    }

    private void updateFareRule(UserSession admin) {
        FareRule current = prompter.choose("Select a class:", pricingRulesService.listFareRules(),
                rule -> rule.classCode() + " " + rule.className());
        io.println("Press Enter to keep the value shown in brackets.");
        FareRule changes = new FareRule(current.classCode(), current.className(),
                prompter.amountOrKeep("Rate per km", current.ratePerKm()),
                prompter.amountOrKeep("Reservation charge", current.reservationCharge()),
                prompter.amountOrKeep("Tax percent", current.taxPercent()));
        pricingRulesService.updateFareRule(admin, changes);
        io.println("Fare rule for " + current.classCode() + " updated.");
    }

    private void listCancellationRules() {
        table.print(List.of("Id", "Rule"), pricingRulesService.listCancellationRules().stream()
                .map(rule -> List.of(String.valueOf(rule.ruleId()), rule.describe())).toList());
    }

    private void addCancellationRule(UserSession admin) {
        io.println("A tier applies when: lower bound < hours before departure <= upper bound.");
        int minHours = prompter.number("Lower bound in hours", 0, 10_000);
        Optional<Integer> maxHours = prompter.optionalNumber("Upper bound in hours", 1, 10_000);
        BigDecimal percent = prompter.amount("Charge percent (e.g. 25)");
        pricingRulesService.addCancellationRule(admin, minHours, maxHours, percent);
        io.println("Cancellation tier added.");
    }

    private void deactivateCancellationRule(UserSession admin) {
        CancellationRule rule = prompter.choose("Select a tier:", pricingRulesService.listCancellationRules(),
                CancellationRule::describe);
        pricingRulesService.deactivateCancellationRule(admin, rule.ruleId());
        io.println("Tier deactivated. Make sure the remaining tiers still cover every time before departure.");
    }
}

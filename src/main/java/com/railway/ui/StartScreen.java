package com.railway.ui;

import com.railway.exception.RailwayException;
import com.railway.exception.ValidationException;
import com.railway.model.RegistrationRequest;
import com.railway.model.UserSession;
import com.railway.model.enums.Gender;
import com.railway.service.AuthService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.admin.AdminScreen;
import com.railway.ui.passenger.PassengerScreen;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Start menu (Login, Register, Exit) and first-run administrator setup. */
public class StartScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final AuthService authService;
    private final PassengerScreen passengerScreen;
    private final AdminScreen adminScreen;
    private final Clock clock;

    public StartScreen(ConsoleIO io, Prompter prompter, AuthService authService, PassengerScreen passengerScreen,
                       AdminScreen adminScreen, Clock clock) {
        this.io = io;
        this.prompter = prompter;
        this.authService = authService;
        this.passengerScreen = passengerScreen;
        this.adminScreen = adminScreen;
        this.clock = clock;
    }

    public void open() {
        if (!ensureAdministratorExists()) {
            io.println("An administrator account is required to use the system. Exiting.");
            return;
        }
        new Menu(io, "RAILWAY MANAGEMENT SYSTEM", List.of(
                new Menu.Option("Login", this::login),
                new Menu.Option("Register", this::register)),
                "Exit").run();
        io.println("Goodbye!");
    }

    /** Returns false if the user abandons the first-run setup. */
    private boolean ensureAdministratorExists() {
        while (authService.isAdminSetupRequired()) {
            io.heading("FIRST-RUN SETUP");
            io.println("No administrator account exists yet. Create one now (enter 0 to exit).");
            try {
                createAdministrator();
                io.println("Administrator created. Please log in.");
            } catch (OperationCancelledException e) {
                return false;
            } catch (RailwayException e) {
                io.println("!! " + e.getMessage());
            }
        }
        return true;
    }

    private void createAdministrator() {
        String loginId = prompter.text("Admin login ID", InputValidator::loginId);
        char[] password = askNewPassword();
        try {
            authService.createInitialAdmin(loginId, password);
        } finally {
            Secrets.wipe(password);
        }
    }

    private void login() {
        String loginId = prompter.text("Login ID", value -> InputValidator.requiredText(value, "Login ID", 30));
        char[] password = prompter.secret("Password", value -> { });
        UserSession session;
        try {
            session = authService.login(loginId, password);
        } finally {
            Secrets.wipe(password);
        }
        io.println("Welcome, " + session.loginId() + "!");
        if (session.isAdmin()) {
            adminScreen.open(session);
        } else {
            passengerScreen.open(session);
        }
        io.println("Logged out.");
    }

    private void register() {
        io.println("Passenger registration (enter 0 at any prompt to cancel).");
        LocalDate today = LocalDate.now(clock);
        RegistrationRequest request = new RegistrationRequest(
                prompter.text("Login ID", InputValidator::loginId),
                askNewPassword(),
                prompter.text("Full name", InputValidator::personName),
                prompter.text("Email", InputValidator::email),
                prompter.text("Phone (10 digits)", InputValidator::phone),
                prompter.ask("Date of birth (dd-MM-yyyy)", input -> InputValidator.dateOfBirth(parseDate(input), today)),
                prompter.ask("Gender (M/F/O)", Gender::fromCode));
        try {
            authService.registerPassenger(request);
        } finally {
            Secrets.wipe(request.password());
        }
        io.println("Registration successful. You can now log in.");
    }

    private char[] askNewPassword() {
        char[] password = prompter.secret("Password (8+ chars, letters and digits)", InputValidator::password);
        prompter.secret("Repeat password", repeated -> Secrets.requireSame(password, repeated));
        return password;
    }

    private LocalDate parseDate(String input) {
        try {
            return LocalDate.parse(input, DisplayFormats.DATE);
        } catch (DateTimeParseException e) {
            throw new ValidationException("Enter the date as dd-MM-yyyy, e.g. 25-12-1995.");
        }
    }
}

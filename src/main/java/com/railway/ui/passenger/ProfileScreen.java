package com.railway.ui.passenger;

import com.railway.model.PassengerProfile;
import com.railway.model.UserSession;
import com.railway.model.enums.Gender;
import com.railway.service.AuthService;
import com.railway.service.ProfileService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Menu;
import com.railway.ui.Prompter;
import com.railway.ui.Secrets;

import java.util.List;

/** View / Update Profile, including password change. */
public class ProfileScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final ProfileService profileService;
    private final AuthService authService;

    public ProfileScreen(ConsoleIO io, Prompter prompter, ProfileService profileService, AuthService authService) {
        this.io = io;
        this.prompter = prompter;
        this.profileService = profileService;
        this.authService = authService;
    }

    public void open(UserSession passenger) {
        new Menu(io, "MY PROFILE", List.of(
                new Menu.Option("View profile", () -> printProfile(profileService.getProfile(passenger))),
                new Menu.Option("Update profile", () -> updateProfile(passenger)),
                new Menu.Option("Change password", () -> changePassword(passenger))),
                "Back").run();
    }

    private void printProfile(PassengerProfile profile) {
        io.println("Name          : " + profile.fullName());
        io.println("Email         : " + profile.email());
        io.println("Phone         : " + profile.phone());
        io.println("Date of birth : " + DisplayFormats.date(profile.dateOfBirth()));
        io.println("Gender        : " + profile.gender());
    }

    private void updateProfile(UserSession passenger) {
        PassengerProfile current = profileService.getProfile(passenger);
        io.println("Press Enter to keep the value shown in brackets.");
        PassengerProfile changes = new PassengerProfile(passenger.userId(),
                prompter.textOrKeep("Name", current.fullName(), InputValidator::personName),
                prompter.textOrKeep("Email", current.email(), InputValidator::email),
                prompter.textOrKeep("Phone", current.phone(), InputValidator::phone),
                prompter.dateOrKeep("Date of birth", current.dateOfBirth()),
                Gender.fromCode(prompter.textOrKeep("Gender (M/F/O)", current.gender().name(),
                        input -> Gender.fromCode(input).name())));
        profileService.updateProfile(passenger, changes);
        io.println("Profile updated.");
    }

    private void changePassword(UserSession passenger) {
        char[] current = prompter.secret("Current password", value -> { });
        char[] replacement = prompter.secret("New password", InputValidator::password);
        prompter.secret("Repeat new password", value -> Secrets.requireSame(replacement, value));
        try {
            authService.changePassword(passenger, current, replacement);
        } finally {
            Secrets.wipe(current, replacement);
        }
        io.println("Password changed.");
    }
}

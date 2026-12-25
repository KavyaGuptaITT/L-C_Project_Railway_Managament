package com.railway.ui;

import com.railway.exception.DataAccessException;
import com.railway.exception.RailwayException;

import java.util.List;

/**
 * A numbered console menu. Every action runs inside one error boundary, so a
 * cancelled prompt, a broken business rule or a database error is reported and
 * the menu is shown again instead of the application stopping.
 */
public class Menu {

    /** One numbered line of the menu. */
    public record Option(String label, Runnable action) {
    }

    private final ConsoleIO io;
    private final String title;
    private final List<Option> options;
    private final String exitLabel;

    public Menu(ConsoleIO io, String title, List<Option> options, String exitLabel) {
        this.io = io;
        this.title = title;
        this.options = List.copyOf(options);
        this.exitLabel = exitLabel;
    }

    /** Shows the menu until the exit option is chosen. */
    public void run() {
        int exitNumber = options.size() + 1;
        while (true) {
            printOptions(exitNumber);
            int choice = readChoice(exitNumber);
            if (choice == exitNumber) {
                return;
            }
            runSafely(options.get(choice - 1));
        }
    }

    private void printOptions(int exitNumber) {
        io.heading(title);
        for (int i = 0; i < options.size(); i++) {
            io.println(String.format("  %d. %s", i + 1, options.get(i).label()));
        }
        io.println(String.format("  %d. %s", exitNumber, exitLabel));
    }

    private int readChoice(int exitNumber) {
        while (true) {
            String input = io.readLine("Enter choice: ");
            try {
                int choice = Integer.parseInt(input);
                if (choice >= 1 && choice <= exitNumber) {
                    return choice;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the message below
            }
            io.println("  ! Please enter a number from 1 to " + exitNumber + ".");
        }
    }

    private void runSafely(Option option) {
        try {
            option.action().run();
        } catch (OperationCancelledException e) {
            io.println("<< " + e.getMessage() + " Returning to the menu.");
        } catch (DataAccessException e) {
            io.println("!! A database error occurred: " + e.getMessage());
            io.println("   Nothing was saved. Please try again.");
        } catch (RailwayException e) {
            io.println("!! " + e.getMessage());
        }
    }
}

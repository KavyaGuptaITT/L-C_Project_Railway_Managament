package com.railway.ui;

import com.railway.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Typed prompts that follow the console conventions: entering 0 cancels the
 * operation, invalid input shows an error and asks again, and after 3 invalid
 * attempts the operation is abandoned.
 */
public class Prompter {

    private static final String CANCEL_INPUT = "0";
    private static final int MAX_ATTEMPTS = 3;

    private final ConsoleIO io;

    public Prompter(ConsoleIO io) {
        this.io = io;
    }

    /** Asks until {@code parser} accepts the input; the parser throws ValidationException to reject it. */
    public <T> T ask(String label, Function<String, T> parser) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String input = io.readLine(label + ": ");
            cancelIfRequested(input);
            try {
                return parser.apply(input);
            } catch (ValidationException e) {
                io.println("  ! " + e.getMessage());
            }
        }
        throw new OperationCancelledException("Too many invalid attempts.");
    }

    public String text(String label, Function<String, String> validator) {
        return ask(label, validator);
    }

    /** Blank input keeps the current value. */
    public String textOrKeep(String label, String currentValue, Function<String, String> validator) {
        return ask(label + " [" + currentValue + "]", input -> input.isEmpty() ? currentValue : validator.apply(input));
    }

    /** A whole number in range. Because 0 cancels, zero must be typed as "00" where it is allowed. */
    public int number(String label, int min, int max) {
        String hint = min == 0 ? " (" + min + "-" + max + ", type 00 for zero)" : " (" + min + "-" + max + ")";
        return ask(label + hint, input -> parseNumber(input, min, max));
    }

    public Optional<Integer> optionalNumber(String label, int min, int max) {
        return ask(label + " (" + min + "-" + max + ", blank for none)",
                input -> input.isEmpty() ? Optional.empty() : Optional.of(parseNumber(input, min, max)));
    }

    public BigDecimal amount(String label) {
        return ask(label, this::parseAmount);
    }

    public BigDecimal amountOrKeep(String label, BigDecimal currentValue) {
        return ask(label + " [" + currentValue.toPlainString() + "]",
                input -> input.isEmpty() ? currentValue : parseAmount(input));
    }

    public LocalDate date(String label) {
        return ask(label + " (dd-MM-yyyy)", input -> parse(input, () -> LocalDate.parse(input, DisplayFormats.DATE),
                "Enter the date as dd-MM-yyyy, e.g. 25-12-2026."));
    }

    public LocalDate dateOrKeep(String label, LocalDate currentValue) {
        return ask(label + " (dd-MM-yyyy) [" + DisplayFormats.date(currentValue) + "]",
                input -> input.isEmpty() ? currentValue
                        : parse(input, () -> LocalDate.parse(input, DisplayFormats.DATE),
                        "Enter the date as dd-MM-yyyy, e.g. 25-12-2026."));
    }

    public LocalTime time(String label) {
        return ask(label + " (HH:mm)", this::parseTime);
    }

    public Optional<LocalTime> optionalTime(String label) {
        return ask(label + " (HH:mm, blank for none)",
                input -> input.isEmpty() ? Optional.empty() : Optional.of(parseTime(input)));
    }

    public boolean confirm(String question) {
        return ask(question + " (Y/N)", input -> switch (input.toUpperCase()) {
            case "Y", "YES" -> true;
            case "N", "NO" -> false;
            default -> throw new ValidationException("Please answer Y or N.");
        });
    }

    public char[] secret(String label, Consumer<char[]> validator) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            char[] secret = io.readSecret(label + ": ");
            cancelIfRequested(new String(secret));
            try {
                validator.accept(secret);
                return secret;
            } catch (ValidationException e) {
                io.println("  ! " + e.getMessage());
            }
        }
        throw new OperationCancelledException("Too many invalid attempts.");
    }

    /** Shows a numbered list and returns the chosen element. */
    public <T> T choose(String title, List<T> options, Function<T, String> describe) {
        if (options.isEmpty()) {
            throw new OperationCancelledException("There is nothing to choose from.");
        }
        io.println(title);
        for (int i = 0; i < options.size(); i++) {
            io.println(String.format("  %2d. %s", i + 1, describe.apply(options.get(i))));
        }
        return options.get(number("Choose", 1, options.size()) - 1);
    }

    private void cancelIfRequested(String input) {
        if (CANCEL_INPUT.equals(input)) {
            throw new OperationCancelledException("Operation cancelled.");
        }
    }

    private int parseNumber(String input, int min, int max) {
        try {
            int value = Integer.parseInt(input);
            if (value < min || value > max) {
                throw new ValidationException("Enter a number from " + min + " to " + max + ".");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new ValidationException("Enter a whole number.");
        }
    }

    private BigDecimal parseAmount(String input) {
        try {
            return new BigDecimal(input);
        } catch (NumberFormatException e) {
            throw new ValidationException("Enter an amount such as 1.50.");
        }
    }

    private LocalTime parseTime(String input) {
        return parse(input, () -> LocalTime.parse(input, DisplayFormats.TIME), "Enter the time as HH:mm, e.g. 07:45.");
    }

    private <T> T parse(String input, Supplier<T> parser, String message) {
        try {
            return parser.get();
        } catch (DateTimeParseException e) {
            throw new ValidationException(message);
        }
    }
}

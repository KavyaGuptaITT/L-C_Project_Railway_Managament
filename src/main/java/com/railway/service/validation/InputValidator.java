package com.railway.service.validation;

import com.railway.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * Checks and normalises user input. Every method either returns a clean value
 * or throws {@link ValidationException} with a message that can be shown to the user.
 * Both the console and the services use these checks, so rules live in one place.
 */
public final class InputValidator {

    private static final Pattern LOGIN_ID = Pattern.compile("[A-Za-z0-9_.]{4,30}");
    private static final Pattern PERSON_NAME = Pattern.compile("[A-Za-z][A-Za-z .']{1,99}");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("[6-9][0-9]{9}");
    private static final Pattern STATION_CODE = Pattern.compile("[A-Z]{2,10}");
    private static final Pattern TRAIN_NUMBER = Pattern.compile("[0-9]{5}");
    private static final Pattern CLASS_CODE = Pattern.compile("[A-Z0-9]{2,5}");
    private static final Pattern COACH_NUMBER = Pattern.compile("[A-Z]{1,2}[0-9]{1,2}");
    private static final Pattern PNR = Pattern.compile("[0-9]{10}");
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 64;
    private static final int MIN_TRAVELLER_AGE = 1;
    private static final int MAX_TRAVELLER_AGE = 120;

    private InputValidator() {
    }

    public static String loginId(String value) {
        return matching(value, LOGIN_ID, "Login ID must be 4-30 characters: letters, digits, '_' or '.'.");
    }

    public static void password(char[] value) {
        if (value.length < MIN_PASSWORD_LENGTH || value.length > MAX_PASSWORD_LENGTH) {
            throw new ValidationException("Password must be 8-64 characters long.");
        }
        if (!containsLetter(value) || !containsDigit(value)) {
            throw new ValidationException("Password must contain at least one letter and one digit.");
        }
    }

    public static String personName(String value) {
        return matching(value, PERSON_NAME, "Name must start with a letter and contain only letters, spaces, '.' or '''.");
    }

    public static String email(String value) {
        String email = matching(value, EMAIL, "Enter a valid email address, e.g. name@example.com.");
        if (email.length() > 100) {
            throw new ValidationException("Email address must be at most 100 characters.");
        }
        return email.toLowerCase();
    }

    public static String phone(String value) {
        return matching(value, PHONE, "Phone number must be 10 digits starting with 6, 7, 8 or 9.");
    }

    public static LocalDate dateOfBirth(LocalDate value, LocalDate today) {
        if (!value.isBefore(today)) {
            throw new ValidationException("Date of birth must be in the past.");
        }
        if (value.isBefore(today.minusYears(MAX_TRAVELLER_AGE))) {
            throw new ValidationException("Date of birth cannot be more than 120 years ago.");
        }
        return value;
    }

    public static int travellerAge(int value) {
        return inRange(value, MIN_TRAVELLER_AGE, MAX_TRAVELLER_AGE, "Age");
    }

    public static String stationCode(String value) {
        return matching(upper(value), STATION_CODE, "Station code must be 2-10 letters, e.g. NDLS.");
    }

    public static String trainNumber(String value) {
        return matching(value, TRAIN_NUMBER, "Train number must be exactly 5 digits, e.g. 12001.");
    }

    public static String classCode(String value) {
        return matching(upper(value), CLASS_CODE, "Class code must be 2-5 letters or digits, e.g. SL or 3A.");
    }

    public static String coachNumber(String value) {
        return matching(upper(value), COACH_NUMBER, "Coach number must look like S1, B2 or A10.");
    }

    public static String pnr(String value) {
        return matching(value, PNR, "PNR must be exactly 10 digits.");
    }

    public static String requiredText(String value, String fieldName, int maxLength) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new ValidationException(fieldName + " is required.");
        }
        if (trimmed.length() > maxLength) {
            throw new ValidationException(fieldName + " must be at most " + maxLength + " characters.");
        }
        return trimmed;
    }

    public static int inRange(int value, int min, int max, String fieldName) {
        if (value < min || value > max) {
            throw new ValidationException(fieldName + " must be between " + min + " and " + max + ".");
        }
        return value;
    }

    public static BigDecimal money(BigDecimal value, String fieldName) {
        if (value.signum() < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
        if (value.scale() > 2) {
            throw new ValidationException(fieldName + " can have at most 2 decimal places.");
        }
        return value;
    }

    public static BigDecimal percent(BigDecimal value, String fieldName) {
        money(value, fieldName);
        if (value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ValidationException(fieldName + " cannot be more than 100.");
        }
        return value;
    }

    private static String matching(String value, Pattern pattern, String message) {
        String trimmed = value.trim();
        if (!pattern.matcher(trimmed).matches()) {
            throw new ValidationException(message);
        }
        return trimmed;
    }

    private static String upper(String value) {
        return value.trim().toUpperCase();
    }

    private static boolean containsLetter(char[] value) {
        for (char c : value) {
            if (Character.isLetter(c)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsDigit(char[] value) {
        for (char c : value) {
            if (Character.isDigit(c)) {
                return true;
            }
        }
        return false;
    }
}

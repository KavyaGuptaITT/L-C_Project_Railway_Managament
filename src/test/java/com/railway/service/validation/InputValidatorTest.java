package com.railway.service.validation;

import com.railway.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InputValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

    @Test
    void stationCodeIsTrimmedAndUpperCased() {
        assertEquals("NDLS", InputValidator.stationCode("  ndls "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"N", "ND1S", "TOOLONGCODE1"})
    void invalidStationCodesAreRejected(String code) {
        assertThrows(ValidationException.class, () -> InputValidator.stationCode(code));
    }

    @Test
    void emailIsLowerCased() {
        assertEquals("asha@example.com", InputValidator.email("Asha@Example.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "5123456789", "98765432100", "98765abcde"})
    void invalidPhonesAreRejected(String phone) {
        assertThrows(ValidationException.class, () -> InputValidator.phone(phone));
    }

    @ParameterizedTest
    @ValueSource(strings = {"short1", "onlyletters", "12345678"})
    void weakPasswordsAreRejected(String password) {
        assertThrows(ValidationException.class, () -> InputValidator.password(password.toCharArray()));
    }

    @Test
    void passwordWithLettersAndDigitsIsAccepted() {
        assertDoesNotThrow(() -> InputValidator.password("Railway2026".toCharArray()));
    }

    @Test
    void futureDateOfBirthIsRejected() {
        assertThrows(ValidationException.class, () -> InputValidator.dateOfBirth(TODAY.plusDays(1), TODAY));
    }

    @Test
    void travellerAgeMustBeBetween1And120() {
        assertThrows(ValidationException.class, () -> InputValidator.travellerAge(0));
        assertThrows(ValidationException.class, () -> InputValidator.travellerAge(121));
        assertEquals(35, InputValidator.travellerAge(35));
    }

    @Test
    void moneyWithMoreThanTwoDecimalsIsRejected() {
        assertThrows(ValidationException.class, () -> InputValidator.money(new BigDecimal("1.005"), "Rate"));
    }

    @Test
    void percentAbove100IsRejected() {
        assertThrows(ValidationException.class, () -> InputValidator.percent(new BigDecimal("100.01"), "Tax"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123456789", "12345678901", "12345abcde"})
    void invalidPnrsAreRejected(String pnr) {
        assertThrows(ValidationException.class, () -> InputValidator.pnr(pnr));
    }
}

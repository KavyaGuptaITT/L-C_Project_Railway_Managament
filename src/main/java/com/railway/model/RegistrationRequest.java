package com.railway.model;

import com.railway.model.enums.Gender;

import java.time.LocalDate;

/** Details entered on the passenger registration form. */
public record RegistrationRequest(String loginId, char[] password, String fullName, String email,
                                  String phone, LocalDate dateOfBirth, Gender gender) {
}

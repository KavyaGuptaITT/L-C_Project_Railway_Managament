package com.railway.model;

import com.railway.model.enums.Gender;

import java.time.LocalDate;

/** Profile of a registered passenger (Passengers table, one-to-one with Users). */
public record PassengerProfile(int userId, String fullName, String email, String phone,
                               LocalDate dateOfBirth, Gender gender) {
}

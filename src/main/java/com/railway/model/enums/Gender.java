package com.railway.model.enums;

import com.railway.exception.ValidationException;

/** Stored as a single character (M / F / O) in the database. */
public enum Gender {
    M, F, O;

    public static Gender fromCode(String code) {
        for (Gender gender : values()) {
            if (gender.name().equalsIgnoreCase(code.trim())) {
                return gender;
            }
        }
        throw new ValidationException("Gender must be M, F or O.");
    }
}

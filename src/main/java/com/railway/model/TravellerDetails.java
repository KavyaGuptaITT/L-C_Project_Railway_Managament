package com.railway.model;

import com.railway.model.enums.Gender;

/** Name, age and gender entered for one traveller while booking. */
public record TravellerDetails(String name, int age, Gender gender) {
}

package com.railway.ui.passenger;

import com.railway.model.ClassAvailability;
import com.railway.model.TrainSearchResult;

/** The train run and class a passenger picked from the search results. */
record JourneySelection(TrainSearchResult train, ClassAvailability travelClass) {
}

package com.railway.model;

import com.railway.model.enums.TrainType;

/** A train (Trains table). */
public record Train(int trainId, String trainNumber, String trainName, TrainType trainType, boolean active) {

    public String displayName() {
        return trainNumber + " " + trainName;
    }
}

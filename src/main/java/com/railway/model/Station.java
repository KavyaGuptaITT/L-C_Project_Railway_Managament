package com.railway.model;

/** A railway station (Stations table). */
public record Station(int stationId, String code, String name, String city, String state, boolean active) {

    public String displayName() {
        return name + " (" + code + ")";
    }
}

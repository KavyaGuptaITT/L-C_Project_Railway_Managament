package com.railway.service;

import com.railway.dao.ScheduleDao;
import com.railway.dao.StationDao;
import com.railway.dao.TrainDao;
import com.railway.dao.TravelClassDao;
import com.railway.exception.EntityNotFoundException;
import com.railway.model.Station;
import com.railway.model.Train;
import com.railway.model.TrainSchedule;
import com.railway.model.TravelClass;

import java.sql.Connection;
import java.sql.SQLException;

/** Finds trains, stations, classes and schedules or explains clearly that they do not exist. */
public class ReferenceDataLookup {

    private final TrainDao trainDao;
    private final StationDao stationDao;
    private final TravelClassDao travelClassDao;
    private final ScheduleDao scheduleDao;

    public ReferenceDataLookup(TrainDao trainDao, StationDao stationDao, TravelClassDao travelClassDao,
                               ScheduleDao scheduleDao) {
        this.trainDao = trainDao;
        this.stationDao = stationDao;
        this.travelClassDao = travelClassDao;
        this.scheduleDao = scheduleDao;
    }

    public Train requireTrain(Connection connection, String trainNumber) throws SQLException {
        return trainDao.findByNumber(connection, trainNumber)
                .orElseThrow(() -> new EntityNotFoundException("No train with number " + trainNumber + "."));
    }

    public Train requireTrain(Connection connection, int trainId) throws SQLException {
        return trainDao.findById(connection, trainId)
                .orElseThrow(() -> new EntityNotFoundException("No train with id " + trainId + "."));
    }

    public Station requireStation(Connection connection, String stationCode) throws SQLException {
        return stationDao.findByCode(connection, stationCode)
                .orElseThrow(() -> new EntityNotFoundException("No station with code " + stationCode + "."));
    }

    public Station requireActiveStation(Connection connection, String stationCode) throws SQLException {
        Station station = requireStation(connection, stationCode);
        if (!station.active()) {
            throw new EntityNotFoundException("Station " + stationCode + " is not in service.");
        }
        return station;
    }

    public Station requireActiveStation(Connection connection, int stationId) throws SQLException {
        Station station = stationDao.findById(connection, stationId)
                .orElseThrow(() -> new EntityNotFoundException("No station with id " + stationId + "."));
        if (!station.active()) {
            throw new EntityNotFoundException("Station " + station.code() + " is not in service.");
        }
        return station;
    }

    public TravelClass requireTravelClass(Connection connection, Train train, String classCode) throws SQLException {
        return travelClassDao.findByTrainAndCode(connection, train.trainId(), classCode)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Train " + train.trainNumber() + " has no " + classCode + " class."));
    }

    public TrainSchedule requireSchedule(Connection connection, int scheduleId) throws SQLException {
        return scheduleDao.findById(connection, scheduleId)
                .orElseThrow(() -> new EntityNotFoundException("No train run with schedule id " + scheduleId + "."));
    }
}

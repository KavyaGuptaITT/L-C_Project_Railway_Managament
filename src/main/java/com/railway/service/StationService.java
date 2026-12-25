package com.railway.service;

import com.railway.dao.StationDao;
import com.railway.db.TransactionManager;
import com.railway.exception.ValidationException;
import com.railway.model.Station;
import com.railway.model.UserSession;
import com.railway.service.validation.InputValidator;

import java.util.List;

/** Administrator maintenance of stations. Stations are never deleted, only taken out of service. */
public class StationService {

    private final TransactionManager transactionManager;
    private final StationDao stationDao;
    private final ReferenceDataLookup lookup;
    private final AuditService auditService;

    public StationService(TransactionManager transactionManager, StationDao stationDao,
                          ReferenceDataLookup lookup, AuditService auditService) {
        this.transactionManager = transactionManager;
        this.stationDao = stationDao;
        this.lookup = lookup;
        this.auditService = auditService;
    }

    public List<Station> listStations() {
        return transactionManager.withConnection(stationDao::findAll);
    }

    public void addStation(UserSession admin, Station draft) {
        Station valid = validated(draft);
        transactionManager.inTransaction(connection -> {
            if (stationDao.findByCode(connection, valid.code()).isPresent()) {
                throw new ValidationException("Station code " + valid.code() + " already exists.");
            }
            int stationId = stationDao.insert(connection, valid);
            auditService.record(connection, admin, new AuditEvent("STATION_ADDED", "Station",
                    String.valueOf(stationId), valid.displayName()));
            return stationId;
        });
    }

    public void updateStation(UserSession admin, Station changes) {
        Station valid = validated(changes);
        transactionManager.runInTransaction(connection -> {
            Station existing = lookup.requireStation(connection, valid.code());
            stationDao.update(connection, new Station(existing.stationId(), existing.code(), valid.name(),
                    valid.city(), valid.state(), existing.active()));
            auditService.record(connection, admin, new AuditEvent("STATION_UPDATED", "Station",
                    String.valueOf(existing.stationId()), valid.displayName()));
        });
    }

    public void setStationActive(UserSession admin, String stationCode, boolean active) {
        String code = InputValidator.stationCode(stationCode);
        transactionManager.runInTransaction(connection -> {
            Station station = lookup.requireStation(connection, code);
            stationDao.setActive(connection, station.stationId(), active);
            auditService.record(connection, admin, new AuditEvent(active ? "STATION_ACTIVATED" : "STATION_DEACTIVATED",
                    "Station", String.valueOf(station.stationId()), station.displayName()));
        });
    }

    private Station validated(Station draft) {
        return new Station(draft.stationId(),
                InputValidator.stationCode(draft.code()),
                InputValidator.requiredText(draft.name(), "Station name", 100),
                InputValidator.requiredText(draft.city(), "City", 50),
                InputValidator.requiredText(draft.state(), "State", 50),
                draft.active());
    }
}

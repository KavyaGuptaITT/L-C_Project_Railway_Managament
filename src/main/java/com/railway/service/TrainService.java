package com.railway.service;

import com.railway.dao.FareRuleDao;
import com.railway.dao.SeatDao;
import com.railway.dao.TrainDao;
import com.railway.dao.TravelClassDao;
import com.railway.db.TransactionManager;
import com.railway.exception.ValidationException;
import com.railway.model.Train;
import com.railway.model.TravelClass;
import com.railway.model.UserSession;
import com.railway.service.validation.InputValidator;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Administrator maintenance of trains, their travel classes and coaches.
 * Nothing is hard-deleted: trains and classes are deactivated instead.
 */
public class TrainService {

    private static final int MAX_WAITLIST_LIMIT = 500;
    private static final int MAX_SEATS_PER_COACH = 100;

    private final TransactionManager transactionManager;
    private final TrainDao trainDao;
    private final TravelClassDao travelClassDao;
    private final SeatDao seatDao;
    private final FareRuleDao fareRuleDao;
    private final ReferenceDataLookup lookup;
    private final AuditService auditService;

    public TrainService(TransactionManager transactionManager, TrainDao trainDao, TravelClassDao travelClassDao,
                        SeatDao seatDao, FareRuleDao fareRuleDao, ReferenceDataLookup lookup,
                        AuditService auditService) {
        this.transactionManager = transactionManager;
        this.trainDao = trainDao;
        this.travelClassDao = travelClassDao;
        this.seatDao = seatDao;
        this.fareRuleDao = fareRuleDao;
        this.lookup = lookup;
        this.auditService = auditService;
    }

    public List<Train> listTrains() {
        return transactionManager.withConnection(trainDao::findAll);
    }

    public List<TravelClass> listClasses(String trainNumber) {
        return transactionManager.withConnection(connection ->
                travelClassDao.findByTrain(connection, lookup.requireTrain(connection, trainNumber).trainId()));
    }

    public void addTrain(UserSession admin, Train draft) {
        Train valid = validated(draft);
        transactionManager.runInTransaction(connection -> {
            if (trainDao.findByNumber(connection, valid.trainNumber()).isPresent()) {
                throw new ValidationException("Train number " + valid.trainNumber() + " already exists.");
            }
            int trainId = trainDao.insert(connection, valid);
            audit(connection, admin, "TRAIN_ADDED", trainId, valid.displayName());
        });
    }

    public void updateTrain(UserSession admin, Train changes) {
        Train valid = validated(changes);
        transactionManager.runInTransaction(connection -> {
            Train existing = lookup.requireTrain(connection, valid.trainNumber());
            trainDao.update(connection, new Train(existing.trainId(), existing.trainNumber(), valid.trainName(),
                    valid.trainType(), existing.active()));
            audit(connection, admin, "TRAIN_UPDATED", existing.trainId(), valid.displayName());
        });
    }

    /** Soft delete or restore. Existing bookings stay valid either way. */
    public void setTrainActive(UserSession admin, String trainNumber, boolean active) {
        transactionManager.runInTransaction(connection -> {
            Train train = lookup.requireTrain(connection, trainNumber);
            trainDao.setActive(connection, train.trainId(), active);
            audit(connection, admin, active ? "TRAIN_ACTIVATED" : "TRAIN_DEACTIVATED", train.trainId(), train.displayName());
        });
    }

    public void addTravelClass(UserSession admin, String trainNumber, String classCode, int waitlistLimit) {
        String code = InputValidator.classCode(classCode);
        InputValidator.inRange(waitlistLimit, 0, MAX_WAITLIST_LIMIT, "Waiting-list limit");
        transactionManager.runInTransaction(connection -> {
            Train train = lookup.requireTrain(connection, trainNumber);
            requireFareRule(connection, code);
            if (travelClassDao.findByTrainAndCode(connection, train.trainId(), code).isPresent()) {
                throw new ValidationException("Train " + train.trainNumber() + " already has a " + code + " class.");
            }
            int classId = travelClassDao.insert(connection, train.trainId(), code, waitlistLimit);
            audit(connection, admin, "CLASS_ADDED", classId, train.trainNumber() + " " + code);
        });
    }

    public void addCoach(UserSession admin, String trainNumber, String classCode, String coachNumber, int seatCount) {
        String code = InputValidator.classCode(classCode);
        String coach = InputValidator.coachNumber(coachNumber);
        InputValidator.inRange(seatCount, 1, MAX_SEATS_PER_COACH, "Seats in coach");
        transactionManager.runInTransaction(connection -> {
            Train train = lookup.requireTrain(connection, trainNumber);
            TravelClass travelClass = lookup.requireTravelClass(connection, train, code);
            if (seatDao.coachExists(connection, travelClass.travelClassId(), coach)) {
                throw new ValidationException("Coach " + coach + " already exists in " + code + ".");
            }
            seatDao.insertCoach(connection, travelClass.travelClassId(), code, coach, seatCount);
            audit(connection, admin, "COACH_ADDED", travelClass.travelClassId(),
                    train.trainNumber() + " " + code + " coach " + coach + " with " + seatCount + " seats");
        });
    }

    public void updateWaitlistLimit(UserSession admin, String trainNumber, String classCode, int waitlistLimit) {
        String code = InputValidator.classCode(classCode);
        InputValidator.inRange(waitlistLimit, 0, MAX_WAITLIST_LIMIT, "Waiting-list limit");
        transactionManager.runInTransaction(connection -> {
            TravelClass travelClass = lookup.requireTravelClass(connection, lookup.requireTrain(connection, trainNumber), code);
            travelClassDao.updateWaitlistLimit(connection, travelClass.travelClassId(), waitlistLimit);
            audit(connection, admin, "WAITLIST_LIMIT_CHANGED", travelClass.travelClassId(),
                    trainNumber + " " + code + " limit " + waitlistLimit);
        });
    }

    public void setTravelClassActive(UserSession admin, String trainNumber, String classCode, boolean active) {
        String code = InputValidator.classCode(classCode);
        transactionManager.runInTransaction(connection -> {
            TravelClass travelClass = lookup.requireTravelClass(connection, lookup.requireTrain(connection, trainNumber), code);
            travelClassDao.setActive(connection, travelClass.travelClassId(), active);
            audit(connection, admin, active ? "CLASS_ACTIVATED" : "CLASS_DEACTIVATED",
                    travelClass.travelClassId(), trainNumber + " " + code);
        });
    }

    private void requireFareRule(Connection connection, String classCode) throws SQLException {
        if (fareRuleDao.findByClassCode(connection, classCode).isEmpty()) {
            throw new ValidationException("No fare rule exists for class " + classCode
                    + ". Create the fare rule before adding the class.");
        }
    }

    private Train validated(Train draft) {
        return new Train(draft.trainId(),
                InputValidator.trainNumber(draft.trainNumber()),
                InputValidator.requiredText(draft.trainName(), "Train name", 100),
                draft.trainType(),
                draft.active());
    }

    private void audit(Connection connection, UserSession admin, String action, int entityId, String details)
            throws SQLException {
        auditService.record(connection, admin, new AuditEvent(action, "Train", String.valueOf(entityId), details));
    }
}

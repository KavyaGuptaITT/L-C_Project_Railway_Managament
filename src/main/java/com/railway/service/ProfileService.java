package com.railway.service;

import com.railway.dao.PassengerDao;
import com.railway.db.TransactionManager;
import com.railway.exception.EntityNotFoundException;
import com.railway.exception.ValidationException;
import com.railway.model.PassengerProfile;
import com.railway.model.UserSession;
import com.railway.service.validation.InputValidator;

import java.time.Clock;
import java.time.LocalDate;

/** Lets a passenger view and update their own profile. */
public class ProfileService {

    private final TransactionManager transactionManager;
    private final PassengerDao passengerDao;
    private final AuditService auditService;
    private final Clock clock;

    public ProfileService(TransactionManager transactionManager, PassengerDao passengerDao,
                          AuditService auditService, Clock clock) {
        this.transactionManager = transactionManager;
        this.passengerDao = passengerDao;
        this.auditService = auditService;
        this.clock = clock;
    }

    public PassengerProfile getProfile(UserSession session) {
        return transactionManager.withConnection(connection -> passengerDao.findByUserId(connection, session.userId()))
                .orElseThrow(() -> new EntityNotFoundException("No passenger profile exists for this account."));
    }

    public void updateProfile(UserSession session, PassengerProfile changes) {
        PassengerProfile valid = new PassengerProfile(
                session.userId(),
                InputValidator.personName(changes.fullName()),
                InputValidator.email(changes.email()),
                InputValidator.phone(changes.phone()),
                InputValidator.dateOfBirth(changes.dateOfBirth(), LocalDate.now(clock)),
                changes.gender());
        transactionManager.runInTransaction(connection -> {
            if (passengerDao.isEmailTakenByOtherUser(connection, valid.email(), session.userId())) {
                throw new ValidationException("This email address is used by another account.");
            }
            passengerDao.update(connection, valid);
            auditService.record(connection, session,
                    new AuditEvent("PROFILE_UPDATED", "Passenger", String.valueOf(session.userId()), valid.email()));
        });
    }
}

package com.railway.service;

import com.railway.dao.PassengerDao;
import com.railway.dao.UserDao;
import com.railway.db.TransactionManager;
import com.railway.exception.AuthenticationException;
import com.railway.exception.BusinessRuleException;
import com.railway.exception.ValidationException;
import com.railway.model.PassengerProfile;
import com.railway.model.RegistrationRequest;
import com.railway.model.User;
import com.railway.model.UserSession;
import com.railway.model.enums.Role;
import com.railway.service.security.PasswordHasher;
import com.railway.service.validation.InputValidator;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;

/** Registration, login, first-run administrator setup and password changes. */
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Invalid login ID or password.";

    private final TransactionManager transactionManager;
    private final UserDao userDao;
    private final PassengerDao passengerDao;
    private final PasswordHasher passwordHasher;
    private final AuditService auditService;
    private final Clock clock;

    public AuthService(TransactionManager transactionManager, UserDao userDao, PassengerDao passengerDao,
                       PasswordHasher passwordHasher, AuditService auditService, Clock clock) {
        this.transactionManager = transactionManager;
        this.userDao = userDao;
        this.passengerDao = passengerDao;
        this.passwordHasher = passwordHasher;
        this.auditService = auditService;
        this.clock = clock;
    }

    public boolean isAdminSetupRequired() {
        return !transactionManager.withConnection(connection -> userDao.existsActiveWithRole(connection, Role.ADMIN));
    }

    public void createInitialAdmin(String loginId, char[] password) {
        String validLoginId = InputValidator.loginId(loginId);
        InputValidator.password(password);
        transactionManager.inTransaction(connection -> {
            if (userDao.existsActiveWithRole(connection, Role.ADMIN)) {
                throw new BusinessRuleException("An administrator already exists.");
            }
            requireUnusedLoginId(connection, validLoginId);
            int userId = userDao.insert(connection, validLoginId, passwordHasher.hash(password), Role.ADMIN);
            auditService.recordSystem(connection,
                    new AuditEvent("ADMIN_CREATED", "User", String.valueOf(userId), "First-run administrator " + validLoginId));
            return userId;
        });
    }

    public void registerPassenger(RegistrationRequest request) {
        RegistrationRequest valid = validated(request);
        transactionManager.inTransaction(connection -> {
            requireUnusedLoginId(connection, valid.loginId());
            if (passengerDao.isEmailTakenByOtherUser(connection, valid.email(), 0)) {
                throw new ValidationException("This email address is already registered.");
            }
            int userId = userDao.insert(connection, valid.loginId(), passwordHasher.hash(valid.password()), Role.PASSENGER);
            passengerDao.insert(connection, new PassengerProfile(userId, valid.fullName(), valid.email(),
                    valid.phone(), valid.dateOfBirth(), valid.gender()));
            auditService.recordSystem(connection,
                    new AuditEvent("PASSENGER_REGISTERED", "User", String.valueOf(userId), valid.loginId()));
            return userId;
        });
    }

    /** Returns the session of the user; the same message is used for unknown IDs and wrong passwords. */
    public UserSession login(String loginId, char[] password) {
        User user = transactionManager.withConnection(connection -> userDao.findByLoginId(connection, loginId.trim()))
                .orElseThrow(() -> new AuthenticationException(INVALID_CREDENTIALS));
        if (!passwordHasher.matches(password, user.password())) {
            throw new AuthenticationException(INVALID_CREDENTIALS);
        }
        if (!user.active()) {
            throw new AuthenticationException("This account has been deactivated.");
        }
        return new UserSession(user.userId(), user.loginId(), user.role());
    }

    public void changePassword(UserSession session, char[] currentPassword, char[] newPassword) {
        InputValidator.password(newPassword);
        transactionManager.runInTransaction(connection -> {
            User user = userDao.findByLoginId(connection, session.loginId())
                    .orElseThrow(() -> new AuthenticationException("Your account no longer exists."));
            if (!passwordHasher.matches(currentPassword, user.password())) {
                throw new AuthenticationException("Current password is incorrect.");
            }
            userDao.updatePassword(connection, user.userId(), passwordHasher.hash(newPassword));
            auditService.record(connection, session,
                    new AuditEvent("PASSWORD_CHANGED", "User", String.valueOf(user.userId()), ""));
        });
    }

    private RegistrationRequest validated(RegistrationRequest request) {
        InputValidator.password(request.password());
        LocalDate today = LocalDate.now(clock);
        return new RegistrationRequest(
                InputValidator.loginId(request.loginId()),
                request.password(),
                InputValidator.personName(request.fullName()),
                InputValidator.email(request.email()),
                InputValidator.phone(request.phone()),
                InputValidator.dateOfBirth(request.dateOfBirth(), today),
                request.gender());
    }

    private void requireUnusedLoginId(Connection connection, String loginId) throws SQLException {
        if (userDao.existsByLoginId(connection, loginId)) {
            throw new ValidationException("Login ID '" + loginId + "' is already taken.");
        }
    }
}

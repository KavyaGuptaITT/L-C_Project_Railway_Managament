package com.railway.service;

import com.railway.dao.CancellationRuleDao;
import com.railway.dao.FareRuleDao;
import com.railway.db.TransactionManager;
import com.railway.exception.EntityNotFoundException;
import com.railway.exception.ValidationException;
import com.railway.model.CancellationRule;
import com.railway.model.FareRule;
import com.railway.model.UserSession;
import com.railway.service.validation.InputValidator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Administrator maintenance of fare rules and cancellation tiers. */
public class PricingRulesService {

    private final TransactionManager transactionManager;
    private final FareRuleDao fareRuleDao;
    private final CancellationRuleDao cancellationRuleDao;
    private final AuditService auditService;

    public PricingRulesService(TransactionManager transactionManager, FareRuleDao fareRuleDao,
                               CancellationRuleDao cancellationRuleDao, AuditService auditService) {
        this.transactionManager = transactionManager;
        this.fareRuleDao = fareRuleDao;
        this.cancellationRuleDao = cancellationRuleDao;
        this.auditService = auditService;
    }

    public List<FareRule> listFareRules() {
        return transactionManager.withConnection(fareRuleDao::findAll);
    }

    public List<CancellationRule> listCancellationRules() {
        return transactionManager.withConnection(cancellationRuleDao::findActive);
    }

    public void updateFareRule(UserSession admin, FareRule changes) {
        if (changes.ratePerKm().signum() <= 0) {
            throw new ValidationException("Rate per km must be greater than zero.");
        }
        InputValidator.money(changes.ratePerKm(), "Rate per km");
        InputValidator.money(changes.reservationCharge(), "Reservation charge");
        InputValidator.percent(changes.taxPercent(), "Tax percent");
        transactionManager.runInTransaction(connection -> {
            fareRuleDao.findByClassCode(connection, changes.classCode())
                    .orElseThrow(() -> new EntityNotFoundException("No fare rule for class " + changes.classCode() + "."));
            fareRuleDao.update(connection, changes);
            auditService.record(connection, admin, new AuditEvent("FARE_RULE_UPDATED", "FareRule", changes.classCode(),
                    "Rate " + changes.ratePerKm() + "/km, reservation " + changes.reservationCharge()
                            + ", tax " + changes.taxPercent() + "%"));
        });
    }

    /** Adds a tier; tiers may not overlap, so every moment before departure has exactly one rule. */
    public void addCancellationRule(UserSession admin, int minHoursBefore, Optional<Integer> maxHoursBefore,
                                    BigDecimal chargePercent) {
        CancellationRule rule = validatedRule(minHoursBefore, maxHoursBefore, chargePercent);
        transactionManager.runInTransaction(connection -> {
            Optional<CancellationRule> clash = cancellationRuleDao.findActive(connection).stream()
                    .filter(rule::overlaps).findFirst();
            if (clash.isPresent()) {
                throw new ValidationException("This tier overlaps the existing tier \"" + clash.get().describe() + "\".");
            }
            cancellationRuleDao.insert(connection, rule);
            auditService.record(connection, admin,
                    new AuditEvent("CANCELLATION_RULE_ADDED", "CancellationRule", "", rule.describe()));
        });
    }

    public void deactivateCancellationRule(UserSession admin, int ruleId) {
        transactionManager.runInTransaction(connection -> {
            if (!cancellationRuleDao.deactivate(connection, ruleId)) {
                throw new EntityNotFoundException("No active cancellation rule with id " + ruleId + ".");
            }
            auditService.record(connection, admin, new AuditEvent("CANCELLATION_RULE_DEACTIVATED",
                    "CancellationRule", String.valueOf(ruleId), ""));
        });
    }

    private CancellationRule validatedRule(int minHoursBefore, Optional<Integer> maxHoursBefore,
                                           BigDecimal chargePercent) {
        InputValidator.inRange(minHoursBefore, 0, 10_000, "Minimum hours");
        if (maxHoursBefore.isPresent() && maxHoursBefore.get() <= minHoursBefore) {
            throw new ValidationException("Maximum hours must be greater than minimum hours.");
        }
        InputValidator.percent(chargePercent, "Charge percent");
        return new CancellationRule(0, minHoursBefore, maxHoursBefore, chargePercent);
    }
}

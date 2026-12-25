package com.railway.service;

import com.railway.dao.ScheduleDao;
import com.railway.dao.TravelClassDao;
import com.railway.db.TransactionManager;
import com.railway.exception.BusinessRuleException;
import com.railway.exception.EntityNotFoundException;
import com.railway.model.ChartOutcome;
import com.railway.model.TrainSchedule;
import com.railway.model.TravelClass;
import com.railway.model.UserSession;
import com.railway.model.enums.ScheduleStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Closes a run's waiting list: when the administrator prepares the chart, and
 * automatically for runs that have already departed. Remaining waiting-list
 * travellers are cancelled with a full refund.
 */
public class ChartService {

    private final TransactionManager transactionManager;
    private final ScheduleDao scheduleDao;
    private final TravelClassDao travelClassDao;
    private final WaitlistManager waitlistManager;
    private final AuditService auditService;
    private final Clock clock;

    public ChartService(TransactionManager transactionManager, ScheduleDao scheduleDao, TravelClassDao travelClassDao,
                        WaitlistManager waitlistManager, AuditService auditService, Clock clock) {
        this.transactionManager = transactionManager;
        this.scheduleDao = scheduleDao;
        this.travelClassDao = travelClassDao;
        this.waitlistManager = waitlistManager;
        this.auditService = auditService;
        this.clock = clock;
    }

    public ChartOutcome prepareChart(UserSession admin, int scheduleId) {
        return transactionManager.inTransaction(connection -> {
            TrainSchedule schedule = scheduleDao.findByIdForUpdate(connection, scheduleId)
                    .orElseThrow(() -> new EntityNotFoundException("No train run with schedule id " + scheduleId + "."));
            if (!schedule.isOpenForBooking()) {
                throw new BusinessRuleException("The chart can be prepared only for an open run (status: "
                        + schedule.status() + ").");
            }
            scheduleDao.updateStatus(connection, scheduleId, ScheduleStatus.CHART_PREPARED);
            ChartOutcome outcome = closeWaitlists(connection, schedule, "Chart prepared: waiting list cancelled, full refund");
            auditService.record(connection, admin, new AuditEvent("CHART_PREPARED", "TrainSchedule",
                    String.valueOf(scheduleId), outcome.cancelledWaitlisted() + " WL traveller(s) refunded"));
            return outcome;
        });
    }

    /** Marks departed runs as DEPARTED and refunds anyone still waitlisted; returns how many runs were closed. */
    public int closeDepartedRuns() {
        List<Integer> departedIds = transactionManager.withConnection(connection ->
                scheduleDao.findIdsDepartedBefore(connection, LocalDateTime.now(clock)));
        departedIds.forEach(this::closeDepartedRun);
        return departedIds.size();
    }

    private void closeDepartedRun(int scheduleId) {
        transactionManager.runInTransaction(connection -> {
            TrainSchedule schedule = scheduleDao.findByIdForUpdate(connection, scheduleId).orElseThrow();
            if (schedule.status() != ScheduleStatus.OPEN && schedule.status() != ScheduleStatus.CHART_PREPARED) {
                return;
            }
            scheduleDao.updateStatus(connection, scheduleId, ScheduleStatus.DEPARTED);
            ChartOutcome outcome = closeWaitlists(connection, schedule, "Train departed: waiting list cancelled, full refund");
            auditService.recordSystem(connection, new AuditEvent("SCHEDULE_DEPARTED", "TrainSchedule",
                    String.valueOf(scheduleId), outcome.cancelledWaitlisted() + " WL traveller(s) refunded"));
        });
    }

    private ChartOutcome closeWaitlists(Connection connection, TrainSchedule schedule, String reason)
            throws SQLException {
        int cancelled = 0;
        BigDecimal refunded = BigDecimal.ZERO;
        for (TravelClass travelClass : travelClassDao.findByTrain(connection, schedule.trainId())) {
            waitlistManager.lock(connection, schedule.scheduleId(), travelClass.travelClassId());
            cancelled += waitlistManager.currentLength(connection, schedule.scheduleId(), travelClass.travelClassId());
            refunded = refunded.add(waitlistManager.cancelAllWithFullRefund(connection, schedule.scheduleId(),
                    travelClass.travelClassId(), reason));
        }
        return new ChartOutcome(schedule.scheduleId(), cancelled, refunded);
    }
}

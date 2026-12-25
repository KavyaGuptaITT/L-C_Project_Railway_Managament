package com.railway.service;

import com.railway.dao.ReportDao;
import com.railway.db.TransactionManager;
import com.railway.exception.ValidationException;
import com.railway.model.AuditEntry;
import com.railway.model.BookingSummary;
import com.railway.model.ClassOccupancy;

import java.time.LocalDate;
import java.util.List;

/** Administrator reports and the audit trail. */
public class ReportService {

    private static final int MAX_AUDIT_ENTRIES = 200;

    private final TransactionManager transactionManager;
    private final ReportDao reportDao;
    private final ReferenceDataLookup lookup;
    private final AuditService auditService;

    public ReportService(TransactionManager transactionManager, ReportDao reportDao, ReferenceDataLookup lookup,
                         AuditService auditService) {
        this.transactionManager = transactionManager;
        this.reportDao = reportDao;
        this.lookup = lookup;
        this.auditService = auditService;
    }

    public BookingSummary bookingSummary(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new ValidationException("The end date must not be before the start date.");
        }
        return transactionManager.withConnection(connection -> reportDao.bookingSummary(connection, from, to));
    }

    public List<ClassOccupancy> occupancy(int scheduleId) {
        return transactionManager.withConnection(connection -> {
            lookup.requireSchedule(connection, scheduleId);
            return reportDao.occupancyBySchedule(connection, scheduleId);
        });
    }

    public List<AuditEntry> auditTrail(int limit) {
        return auditService.recentEntries(Math.min(Math.max(limit, 1), MAX_AUDIT_ENTRIES));
    }
}

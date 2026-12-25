package com.railway.service;

import com.railway.dao.AuditLogDao;
import com.railway.db.TransactionManager;
import com.railway.model.AuditEntry;
import com.railway.model.UserSession;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Writes the audit trail. Recording happens inside the caller's transaction,
 * so an audit row exists exactly when the audited change was committed.
 */
public class AuditService {

    private final AuditLogDao auditLogDao;
    private final TransactionManager transactionManager;

    public AuditService(AuditLogDao auditLogDao, TransactionManager transactionManager) {
        this.auditLogDao = auditLogDao;
        this.transactionManager = transactionManager;
    }

    public void record(Connection connection, UserSession actor, AuditEvent event) throws SQLException {
        insert(connection, Optional.of(actor.userId()), event);
    }

    public void recordSystem(Connection connection, AuditEvent event) throws SQLException {
        insert(connection, Optional.empty(), event);
    }

    public List<AuditEntry> recentEntries(int limit) {
        return transactionManager.withConnection(connection -> auditLogDao.findRecent(connection, limit));
    }

    private void insert(Connection connection, Optional<Integer> actorId, AuditEvent event) throws SQLException {
        auditLogDao.insert(connection, actorId, event.action(), event.entityName(), event.entityId(), event.details());
    }
}

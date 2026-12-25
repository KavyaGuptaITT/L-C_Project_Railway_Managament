package com.railway.model;

import java.time.LocalDateTime;

/** One row of the audit trail (AuditLogs table). */
public record AuditEntry(long auditId, String actor, String action, String entityName,
                         String entityId, String details, LocalDateTime createdAt) {
}

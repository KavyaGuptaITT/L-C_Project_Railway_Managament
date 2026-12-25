package com.railway.service;

/** What happened, to which record, with a short human-readable description. */
public record AuditEvent(String action, String entityName, String entityId, String details) {
}

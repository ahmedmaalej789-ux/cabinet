package com.cabinet.cabinet.model;

import java.time.LocalDateTime;

public record AuditEntry(
        long id,
        Integer userId,
        String username,
        String actionType,
        String entityType,
        String entityId,
        String details,
        LocalDateTime createdAt) {
}

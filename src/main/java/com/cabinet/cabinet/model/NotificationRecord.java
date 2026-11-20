package com.cabinet.cabinet.model;

import java.time.LocalDateTime;

public record NotificationRecord(
        int id,
        int recipientUserId,
        String title,
        String message,
        String type,
        Integer relatedAppointmentId,
        boolean read,
        LocalDateTime createdAt) {
}

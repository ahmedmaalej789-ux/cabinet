package com.cabinet.cabinet.model;

import java.time.LocalDateTime;

public record AppointmentRecommendation(
        int appointmentId,
        String patientName,
        String doctorId,
        String doctorName,
        String specialty,
        LocalDateTime originalTime,
        LocalDateTime proposedTime,
        String reason,
        int estimatedLoadImprovement) {}

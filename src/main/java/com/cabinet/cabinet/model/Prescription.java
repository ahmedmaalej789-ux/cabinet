package com.cabinet.cabinet.model;

import java.time.LocalDateTime;
import java.util.List;

public record Prescription(
        long id,
        String reference,
        long consultationId,
        String patientTelephone,
        String patientName,
        String doctorId,
        String doctorName,
        String specialty,
        LocalDateTime consultationDate,
        LocalDateTime issuedAt,
        String generalInstructions,
        String status,
        Long amendsPrescriptionId,
        List<PrescriptionItem> items) {
    public Prescription {
        items = items == null ? List.of() : List.copyOf(items);
    }
}

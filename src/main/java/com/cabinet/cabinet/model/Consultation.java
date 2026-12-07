package com.cabinet.cabinet.model;

import java.time.LocalDateTime;

public record Consultation(
        long id,
        String telephonePatient,
        String matriculeMedecin,
        Integer appointmentId,
        LocalDateTime consultationDate,
        String diagnosis,
        String clinicalNotes,
        String treatmentRecommendations,
        String followUpInstructions,
        String doctorName,
        String specialty) {
}

package com.cabinet.cabinet.model;

public record PrescriptionItem(
        long id,
        String medicationName,
        String dosage,
        String frequency,
        String duration,
        String route,
        String instructions) {
    public PrescriptionItem(String medicationName, String dosage, String frequency,
                            String duration, String route, String instructions) {
        this(0, medicationName, dosage, frequency, duration, route, instructions);
    }
}

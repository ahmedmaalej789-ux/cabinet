package com.cabinet.cabinet.model;

public record MedicalProfile(
        String telephonePatient,
        String bloodGroup,
        String knownAllergies,
        String chronicDiseases,
        String medicalHistory,
        String clinicalObservations) {
}

package com.cabinet.cabinet.model;

public enum Role {
    ADMIN("Administrateur"),
    SECRETARY("Secrétaire"),
    DOCTOR("Médecin");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static Role fromString(String str) {
        if (str == null || str.isBlank()) {
            return SECRETARY;
        }
        String clean = str.trim().toUpperCase();
        if (clean.contains("ADMIN")) {
            return ADMIN;
        }
        if (clean.contains("DOCTOR") || clean.contains("MEDECIN")
                || clean.contains("MÉDECIN")) {
            return DOCTOR;
        }
        return SECRETARY;
    }
}

package com.cabinet.cabinet.model;

import java.time.LocalDate;
import java.time.LocalTime;

public record DoctorUnavailability(
        int id,
        String matriculeMedecin,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        Kind kind,
        String reason) {

    public enum Kind {
        HOLIDAY,
        DAY_OFF,
        TEMPORARY,
        BREAK
    }

    public boolean overlaps(LocalTime start, LocalTime end) {
        return start.isBefore(endTime) && end.isAfter(startTime);
    }
}

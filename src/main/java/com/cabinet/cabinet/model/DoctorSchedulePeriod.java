package com.cabinet.cabinet.model;

import java.time.LocalTime;

public record DoctorSchedulePeriod(
        int id,
        String matriculeMedecin,
        int dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        PeriodType periodType) {

    public enum PeriodType {
        WORK,
        BREAK
    }

    public boolean overlaps(LocalTime start, LocalTime end) {
        return start.isBefore(endTime) && end.isAfter(startTime);
    }
}

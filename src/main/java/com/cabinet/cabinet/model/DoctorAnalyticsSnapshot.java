package com.cabinet.cabinet.model;

import java.util.List;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record DoctorAnalyticsSnapshot(
        List<DoctorPerformance> doctors,
        Map<String, Long> appointmentsBySpecialty,
        Map<String, Long> appointmentsByStatus,
        Map<String, Long> appointmentsByMonth,
        Map<String, Long> patientRegistrationsByMonth) {
    public DoctorAnalyticsSnapshot {
        doctors = List.copyOf(doctors);
        appointmentsBySpecialty = Collections.unmodifiableMap(
                new LinkedHashMap<>(appointmentsBySpecialty));
        appointmentsByStatus = Collections.unmodifiableMap(
                new LinkedHashMap<>(appointmentsByStatus));
        appointmentsByMonth = Collections.unmodifiableMap(
                new LinkedHashMap<>(appointmentsByMonth));
        patientRegistrationsByMonth = Collections.unmodifiableMap(
                new LinkedHashMap<>(patientRegistrationsByMonth));
    }
}

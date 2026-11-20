package com.cabinet.cabinet.model;

import java.util.Map;

public record DashboardStats(
        int totalPatients,
        int totalDoctors,
        int totalAppointments,
        int todayAppointments,
        int upcomingAppointments,
        int completedAppointments,
        int cancelledAppointments,
        Map<String, Integer> statusDistribution,
        Map<String, Integer> appointmentsByDoctor,
        Map<String, Integer> appointmentsBySpecialty,
        Map<String, Integer> patientRegistrationTrend) {
}

package com.cabinet.cabinet.model;

public record DoctorPerformance(
        String doctorId,
        String doctorName,
        String specialty,
        long totalAppointments,
        long completedAppointments,
        long cancelledAppointments,
        long pendingAppointments,
        double completionRate,
        double cancellationRate,
        long consultationCount,
        Double scheduleUtilization) {
}

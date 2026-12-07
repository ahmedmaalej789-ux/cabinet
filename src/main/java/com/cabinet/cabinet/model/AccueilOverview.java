package com.cabinet.cabinet.model;

import java.util.List;

public record AccueilOverview(
        int todayAppointments,
        int upcomingAppointments,
        int completedAppointments,
        int cancelledAppointments,
        int unreadNotifications,
        int totalDoctors,
        List<RendezVous> todayUpcoming) {
    public AccueilOverview {
        todayUpcoming = List.copyOf(todayUpcoming);
    }
}

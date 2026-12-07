package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DoctorAnalyticsDAO;
import com.cabinet.cabinet.model.DoctorAnalyticsSnapshot;
import com.cabinet.cabinet.model.DoctorPerformance;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DoctorAnalyticsServiceTest {
    private static class StubAnalyticsDAO extends DoctorAnalyticsDAO {
        private final List<DoctorPerformance> doctors;

        private StubAnalyticsDAO(List<DoctorPerformance> doctors) {
            this.doctors = doctors;
        }

        @Override
        public List<DoctorPerformance> doctorPerformance(
                LocalDate from, LocalDate to, String doctorId, String specialty) {
            return doctors;
        }

        @Override
        public List<ScheduleBlock> scheduleBlocks(String doctorId, String specialty) {
            return List.of(
                    new ScheduleBlock("D1", 1, LocalTime.of(9, 0),
                            LocalTime.of(12, 0), "WORK"),
                    new ScheduleBlock("D1", 1, LocalTime.of(10, 0),
                            LocalTime.of(10, 30), "BREAK"));
        }

        @Override
        public List<UnavailableBlock> unavailability(
                LocalDate from, LocalDate to, String doctorId, String specialty) {
            return List.of(new UnavailableBlock("D1", from,
                    LocalTime.of(11, 0), LocalTime.of(11, 30), "UNAVAILABLE"));
        }

        @Override
        public Map<String, Long> appointmentsBySpecialty(
                LocalDate from, LocalDate to, String doctorId, String specialty) {
            return doctors.isEmpty() ? Map.of() : Map.of("Cardiologie", 3L);
        }

        @Override
        public Map<String, Long> appointmentsByStatus(
                LocalDate from, LocalDate to, String doctorId, String specialty) {
            return doctors.isEmpty() ? Map.of()
                    : Map.of("Effectué", 2L, "Annulé", 1L);
        }

        @Override
        public Map<String, Long> appointmentsByMonth(
                LocalDate from, LocalDate to, String doctorId, String specialty) {
            return doctors.isEmpty() ? Map.of() : Map.of("2026-06", 3L);
        }

        @Override
        public Map<String, Long> patientRegistrationsByMonth(LocalDate from, LocalDate to) {
            return doctors.isEmpty() ? Map.of() : Map.of("2026-06", 4L);
        }
    }

    @AfterEach
    void clearSession() {
        UserSession.getInstance().logout();
    }

    @Test
    void aggregatesSnapshotAndScheduleUtilizationWithoutDbRows() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        DoctorPerformance doctor = new DoctorPerformance("D1", "Doctor One",
                "Cardiologie", 3, 2, 1, 0, 66.7, 33.3, 2, null);
        DoctorAnalyticsService service =
                new DoctorAnalyticsService(new StubAnalyticsDAO(List.of(doctor)));

        DoctorAnalyticsSnapshot result = service.load(
                LocalDate.of(2026, 6, 8), LocalDate.of(2026, 6, 8), null, null);

        assertEquals(1, result.doctors().size());
        assertEquals(50.0, result.doctors().get(0).scheduleUtilization());
        assertEquals(2L, result.appointmentsByStatus().get("Effectué"));
        assertEquals(3L, result.appointmentsBySpecialty().get("Cardiologie"));
        assertEquals(3L, result.appointmentsByMonth().get("2026-06"));
        assertEquals(4L, result.patientRegistrationsByMonth().get("2026-06"));
    }

    @Test
    void returnsEmptyDoctorMetricsAndZeroFilledMonthlyTrend() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        DoctorAnalyticsService service =
                new DoctorAnalyticsService(new StubAnalyticsDAO(List.of()));

        DoctorAnalyticsSnapshot result = service.load(
                LocalDate.of(2026, 6, 8), LocalDate.of(2026, 6, 8), null, null);

        assertTrue(result.doctors().isEmpty());
        assertTrue(result.appointmentsByStatus().isEmpty());
        assertEquals(0L, result.appointmentsByMonth().get("2026-06"));
        assertEquals(0L, result.patientRegistrationsByMonth().get("2026-06"));
    }
}

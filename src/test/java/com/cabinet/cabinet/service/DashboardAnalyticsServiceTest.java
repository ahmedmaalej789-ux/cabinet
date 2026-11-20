package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AnalyticsDAO;
import com.cabinet.cabinet.model.DashboardStats;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DashboardAnalyticsServiceTest {
    @BeforeEach
    void setUp() {
        UserSession.getInstance().logout();
    }

    @Test
    void adminCanReadDashboard() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        DashboardAnalyticsService service =
                new DashboardAnalyticsService(new AnalyticsDAO());
        assertDoesNotThrow(() -> service.getStats(
                LocalDate.now().minusDays(30), LocalDate.now()));
    }

    @Test
    void secretaryCanReadOperationalDashboard() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretary", "Secretary", Role.SECRETARY));
        DashboardAnalyticsService service =
                new DashboardAnalyticsService(new AnalyticsDAO());
        assertDoesNotThrow(() -> service.getStats(null, null));
    }

    @Test
    void unauthorizedDashboardAccessIsRejected() {
        DashboardAnalyticsService service =
                new DashboardAnalyticsService(new AnalyticsDAO());
        assertThrows(SecurityException.class,
                () -> service.getStats(null, null));
    }

    @Test
    void reversedDateRangeIsRejected() {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        DashboardAnalyticsService service =
                new DashboardAnalyticsService(new AnalyticsDAO());
        assertThrows(IllegalArgumentException.class,
                () -> service.getStats(
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 11, 1)));
    }

    @Test
    void dashboardRecordSupportsEmptyAggregations() {
        DashboardStats stats = new DashboardStats(
                0, 0, 0, 0, 0, 0, 0,
                Map.of(), Map.of(), Map.of(), Map.of());
        assertEquals(0, stats.totalAppointments());
        assertTrue(stats.statusDistribution().isEmpty());
    }
}

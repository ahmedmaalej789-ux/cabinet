package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AccueilDAO;
import com.cabinet.cabinet.model.AccueilOverview;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class AccueilServiceTest {
    private final UserSession session = UserSession.getInstance();

    @AfterEach
    void clearSession() {
        session.logout();
    }

    @Test
    void rejectsUnauthenticatedUsers() {
        AccueilService service = service(new AtomicBoolean());

        assertThrows(SecurityException.class, service::loadOverview);
    }

    @Test
    void adminGetsAdministrativeDoctorCount() throws Exception {
        AtomicBoolean includeDoctorCount = new AtomicBoolean();
        session.login(new Utilisateur(1, "admin", "Administrateur", Role.ADMIN));

        AccueilOverview overview = service(includeDoctorCount).loadOverview();

        assertTrue(includeDoctorCount.get());
        assertEquals(4, overview.todayAppointments());
        assertEquals(2, overview.totalDoctors());
    }

    @Test
    void secretaryGetsOperationalOverviewWithoutDoctorCount() throws Exception {
        AtomicBoolean includeDoctorCount = new AtomicBoolean(true);
        session.login(new Utilisateur(2, "secretary", "Secrétaire", Role.SECRETARY));

        AccueilOverview overview = service(includeDoctorCount).loadOverview();

        assertFalse(includeDoctorCount.get());
        assertEquals(0, overview.todayAppointments());
        assertEquals(0, overview.upcomingAppointments());
        assertEquals(0, overview.todayUpcoming().size());
    }

    private AccueilService service(AtomicBoolean includeDoctorCount) {
        AccueilDAO dao = new AccueilDAO() {
            @Override
            public AccueilOverview load(
                    LocalDate today, LocalDateTime now, int unread, boolean includeDoctors) {
                includeDoctorCount.set(includeDoctors);
                return includeDoctors
                        ? new AccueilOverview(4, 8, 3, 1, unread, 2, List.of())
                        : new AccueilOverview(0, 0, 0, 0, unread, 0, List.of());
            }
        };
        NotificationService notifications = new NotificationService() {
            @Override
            public int unreadCount() throws SQLException {
                return 0;
            }
        };
        return new AccueilService(dao, notifications);
    }
}

package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class CalendarAgendaServiceTest {
    private CapturingAppointmentDAO appointmentDAO;
    private CalendarAgendaService service;

    @BeforeEach
    void setUp() {
        appointmentDAO = new CapturingAppointmentDAO();
        service = new CalendarAgendaService(
                appointmentDAO, new MedecinDAO(), new AuditService() {
                    @Override
                    public void record(String action, String entityType,
                                       String entityId, String details) {
                    }
                }, new AppointmentManagementService(null, null) {
                    @Override
                    public void cancel(int id) {
                        appointmentDAO.cancelledId = id;
                    }
                });
        UserSession.getInstance().logout();
    }

    @Test
    void startOfWeekReturnsMonday() {
        assertEquals(LocalDate.of(2026, 11, 16),
                service.startOfWeek(LocalDate.of(2026, 11, 18)));
    }

    @Test
    void previousAndNextNavigationWorkForDaysAndWeeks() {
        LocalDate date = LocalDate.of(2026, 11, 18);
        assertEquals(LocalDate.of(2026, 11, 17),
                service.previous(date, false));
        assertEquals(LocalDate.of(2026, 11, 19),
                service.next(date, false));
        assertEquals(LocalDate.of(2026, 11, 11),
                service.previous(date, true));
        assertEquals(LocalDate.of(2026, 11, 25),
                service.next(date, true));
    }

    @Test
    void secretaryCanCancelAppointment() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretaire", "Secretaire", Role.SECRETARY));

        service.cancelAppointment(42);

        assertEquals(42, appointmentDAO.cancelledId);
    }

    @Test
    void unauthorizedUserCannotCancelAppointment() {
        assertThrows(SecurityException.class,
                () -> service.cancelAppointment(42));
    }

    @Test
    void reversedCalendarRangeIsRejected() {
        UserSession session = UserSession.getInstance();
        session.login(new Utilisateur(1, "admin", "Admin", Role.ADMIN));

        assertThrows(IllegalArgumentException.class,
                () -> service.getAppointments(
                        LocalDate.of(2026, 11, 20),
                        LocalDate.of(2026, 11, 19),
                        null));
    }

    private static class CapturingAppointmentDAO extends RendezVousDAO {
        private int cancelledId;

        @Override
        public void cancel(int id) throws SQLException {
            cancelledId = id;
        }
    }
}

package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PatientHistoryServiceTest {
    private CapturingAppointmentDAO dao;
    private PatientHistoryService service;

    @BeforeEach
    void setUp() {
        dao = new CapturingAppointmentDAO();
        service = new PatientHistoryService(dao);
        UserSession.getInstance().logout();
    }

    @Test
    void secretaryCanReadPatientHistory() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretaire", "Secretaire", Role.SECRETARY));

        List<RendezVous> history = service.getHistory(
                "0611111111", null, null, null, null);

        assertTrue(history.isEmpty());
        assertEquals("0611111111", dao.telephone);
    }

    @Test
    void administratorCanReadPatientHistory() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));

        service.getHistory("0611111111", null, null, null, null);

        assertNotNull(dao.telephone);
    }

    @Test
    void unauthorizedUserCannotReadPatientHistory() {
        assertThrows(SecurityException.class,
                () -> service.getHistory("0611111111", null, null, null, null));
    }

    @Test
    void combinedFiltersAreForwardedToDatabaseQuery() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretaire", "Secretaire", Role.SECRETARY));
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);

        service.getHistory("0611111111", from, to, "MED-1", "Annulé");

        assertEquals(from, dao.from);
        assertEquals(to, dao.to);
        assertEquals("MED-1", dao.matricule);
        assertEquals("Annulé", dao.status);
    }

    @Test
    void reversedDateRangeIsRejected() {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretaire", "Secretaire", Role.SECRETARY));

        assertThrows(IllegalArgumentException.class,
                () -> service.getHistory(
                        "0611111111",
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 1, 1),
                        null,
                        null));
    }

    private static class CapturingAppointmentDAO extends RendezVousDAO {
        private String telephone;
        private LocalDate from;
        private LocalDate to;
        private String matricule;
        private String status;

        @Override
        public List<RendezVous> findByPatient(
                String telephone,
                LocalDate from,
                LocalDate to,
                String matriculeMedecin,
                String status) throws SQLException {
            this.telephone = telephone;
            this.from = from;
            this.to = to;
            this.matricule = matriculeMedecin;
            this.status = status;
            return List.of();
        }
    }
}

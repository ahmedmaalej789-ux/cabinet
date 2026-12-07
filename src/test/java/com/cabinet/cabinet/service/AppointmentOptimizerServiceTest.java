package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DoctorScheduleDAO;
import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentOptimizerServiceTest {
    private final UserSession session = UserSession.getInstance();

    @AfterEach
    void clearSession() {
        session.logout();
    }

    @Test
    void unauthenticatedUserCannotReadRecommendations() {
        AppointmentOptimizerService service = new AppointmentOptimizerService(
                null, null, null, null, null);

        assertThrows(SecurityException.class,
                () -> service.getRecommendations(LocalDate.now(), LocalDate.now()));
    }

    @Test
    void secretaryCanAnalyzeAnEmptySchedule() throws Exception {
        session.login(new Utilisateur(2, "secretary", "Secrétaire", Role.SECRETARY));
        AppointmentOptimizerService service = new AppointmentOptimizerService(
                new RendezVousDAO() {
                    @Override
                    public List<com.cabinet.cabinet.model.RendezVous> findByDateRange(
                            java.time.LocalDateTime start,
                            java.time.LocalDateTime end,
                            String doctor,
                            String status) {
                        return List.of();
                    }
                },
                new MedecinDAO() {
                    @Override
                    public List<com.cabinet.cabinet.model.Medecin> findAll() {
                        return List.of();
                    }
                },
                new DoctorScheduleDAO(),
                new DoctorScheduleService(),
                new AppointmentOptimizationEngine());

        assertTrue(service.getRecommendations(LocalDate.now(), LocalDate.now()).isEmpty());
    }

    @Test
    void rejectsAnalysisRangeLongerThanThirtyOneDays() {
        session.login(new Utilisateur(1, "admin", "Administrateur", Role.ADMIN));
        AppointmentOptimizerService service = new AppointmentOptimizerService(
                null, null, null, null, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.getRecommendations(
                        LocalDate.now(), LocalDate.now().plusDays(31)));
    }
}

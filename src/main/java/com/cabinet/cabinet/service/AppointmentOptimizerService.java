package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.DoctorScheduleDAO;
import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.AppointmentRecommendation;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppointmentOptimizerService {
    private final RendezVousDAO rendezVousDao;
    private final MedecinDAO medecinDao;
    private final DoctorScheduleDAO scheduleDao;
    private final DoctorScheduleService scheduleService;
    private final AppointmentOptimizationEngine engine;

    public AppointmentOptimizerService() {
        this(new RendezVousDAO(), new MedecinDAO(), new DoctorScheduleDAO(),
                new DoctorScheduleService(), new AppointmentOptimizationEngine());
    }

    public AppointmentOptimizerService(
            RendezVousDAO rendezVousDao,
            MedecinDAO medecinDao,
            DoctorScheduleDAO scheduleDao,
            DoctorScheduleService scheduleService,
            AppointmentOptimizationEngine engine) {
        this.rendezVousDao = rendezVousDao;
        this.medecinDao = medecinDao;
        this.scheduleDao = scheduleDao;
        this.scheduleService = scheduleService;
        this.engine = engine;
    }

    public List<AppointmentRecommendation> getRecommendations(
            LocalDate from, LocalDate to) throws SQLException {
        requireAuthorizedUser();
        if (from == null || to == null || to.isBefore(from)
                || to.isAfter(from.plusDays(30))) {
            throw new IllegalArgumentException(
                    "La période d'analyse doit être comprise entre 1 et 31 jours.");
        }

        LocalDateTime now = LocalDateTime.now();
        List<Medecin> doctors = medecinDao.findAll();
        List<RendezVous> appointments = rendezVousDao.findByDateRange(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay().minusNanos(1),
                null, "Planifié");
        Map<String, List<DoctorSchedulePeriod>> periods = new HashMap<>();
        Map<String, List<DoctorUnavailability>> unavailability = new HashMap<>();
        for (Medecin doctor : doctors) {
            periods.put(doctor.getMatricule(),
                    scheduleDao.findPeriods(doctor.getMatricule()));
            for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
                unavailability.put(
                        AppointmentOptimizationEngine.unavailabilityKey(
                                doctor.getMatricule(), date),
                        scheduleDao.findUnavailability(doctor.getMatricule(), date));
            }
        }
        return engine.analyze(
                appointments, doctors, periods, unavailability, from, to, now);
    }

    public void applyRecommendation(AppointmentRecommendation recommendation)
            throws SQLException {
        requireAuthorizedUser();
        if (recommendation == null || recommendation.proposedTime() == null
                || recommendation.originalTime() == null
                || recommendation.proposedTime().equals(recommendation.originalTime())) {
            throw new IllegalArgumentException("La recommandation est invalide.");
        }

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                RendezVous current = rendezVousDao.findById(
                        connection, recommendation.appointmentId());
                if (current == null
                        || !"Planifié".equals(current.getStatut())
                        || !current.getDateHeure().equals(recommendation.originalTime())
                        || !current.getMatriculeMedecin().equals(recommendation.doctorId())) {
                    throw new IllegalStateException(
                            "Ce rendez-vous a changé. Actualisez les recommandations.");
                }

                scheduleService.validateAppointment(
                        connection, current.getMatriculeMedecin(),
                        recommendation.proposedTime(),
                        current.getId());
                rendezVousDao.updateRescheduled(connection, current.getId(),
                        current.getDateHeure(), recommendation.proposedTime());
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            }
        }
    }

    private void requireAuthorizedUser() {
        UserSession session = UserSession.getInstance();
        if (!session.isAdmin() && !session.isSecretary()) {
            throw new SecurityException("Action non autorisée.");
        }
    }
}

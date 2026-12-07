package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.List;

public class CalendarAgendaService {
    private final RendezVousDAO rendezVousDAO;
    private final MedecinDAO medecinDAO;
    private final AppointmentManagementService appointmentManagementService;

    public CalendarAgendaService() {
        this(new RendezVousDAO(), new MedecinDAO());
    }

    public CalendarAgendaService(RendezVousDAO rendezVousDAO, MedecinDAO medecinDAO) {
        this(rendezVousDAO, medecinDAO, new AuditService());
    }

    public CalendarAgendaService(
            RendezVousDAO rendezVousDAO, MedecinDAO medecinDAO,
            AuditService auditService) {
        this(rendezVousDAO, medecinDAO, auditService,
                new AppointmentManagementService(rendezVousDAO, auditService));
    }

    public CalendarAgendaService(
            RendezVousDAO rendezVousDAO, MedecinDAO medecinDAO,
            AuditService auditService,
            AppointmentManagementService appointmentManagementService) {
        this.rendezVousDAO = rendezVousDAO;
        this.medecinDAO = medecinDAO;
        this.appointmentManagementService = appointmentManagementService;
    }

    public List<Medecin> listDoctors() throws SQLException {
        UserSession session = UserSession.getInstance();
        if (!session.isAdmin() && !session.isSecretary()) {
            throw new SecurityException("Action non autorisee.");
        }
        return medecinDAO.findAll();
    }

    public List<RendezVous> getAppointments(
            LocalDate startDate, LocalDate endDate, String matricule)
            throws SQLException {
        UserSession session = UserSession.getInstance();
        if (!session.isAdmin() && !session.isSecretary()) {
            throw new SecurityException("Action non autorisee.");
        }
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Periode calendrier invalide.");
        }
        return rendezVousDAO.findByDateRange(
                startDate.atStartOfDay(),
                endDate.plusDays(1).atStartOfDay().minusNanos(1),
                matricule,
                null);
    }

    public void cancelAppointment(int appointmentId) throws SQLException {
        UserSession session = UserSession.getInstance();
        if (!session.isAdmin() && !session.isSecretary()) {
            throw new SecurityException("Action non autorisee.");
        }
        appointmentManagementService.cancel(appointmentId);
    }

    public LocalDate startOfWeek(LocalDate date) {
        if (date == null) throw new IllegalArgumentException("Date requise.");
        int mondayIndex = WeekFields.ISO.getFirstDayOfWeek().getValue();
        int offset = (date.getDayOfWeek().getValue() - mondayIndex + 7) % 7;
        return date.minusDays(offset);
    }

    public LocalDate previous(LocalDate date, boolean weekly) {
        return date.minus(1, weekly ? ChronoUnit.WEEKS : ChronoUnit.DAYS);
    }

    public LocalDate next(LocalDate date, boolean weekly) {
        return date.plus(1, weekly ? ChronoUnit.WEEKS : ChronoUnit.DAYS);
    }
}

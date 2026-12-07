package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DoctorScheduleDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class DoctorScheduleService {
    public static final Duration APPOINTMENT_DURATION = Duration.ofMinutes(30);

    private final DoctorScheduleDAO scheduleDao;
    private final RendezVousDAO rendezVousDao;

    public DoctorScheduleService() {
        this(new DoctorScheduleDAO(), new RendezVousDAO());
    }

    public DoctorScheduleService(DoctorScheduleDAO scheduleDao, RendezVousDAO rendezVousDao) {
        this.scheduleDao = scheduleDao;
        this.rendezVousDao = rendezVousDao;
    }

    public List<DoctorSchedulePeriod> getPeriods(String matricule) throws SQLException {
        return scheduleDao.findPeriods(matricule);
    }

    public List<DoctorUnavailability> getUnavailability(
            String matricule, LocalDate date) throws SQLException {
        return scheduleDao.findUnavailability(matricule, date);
    }

    public List<DoctorUnavailability> getUnavailability(String matricule)
            throws SQLException {
        return scheduleDao.findUnavailability(matricule);
    }

    public void savePeriod(DoctorSchedulePeriod period) throws SQLException {
        UserSession.getInstance().requireAdmin();
        validatePeriod(period);
        scheduleDao.insertPeriod(period);
    }

    public void deletePeriod(int id) throws SQLException {
        UserSession.getInstance().requireAdmin();
        scheduleDao.deletePeriod(id);
    }

    public void saveUnavailability(DoctorUnavailability unavailable) throws SQLException {
        UserSession.getInstance().requireAdmin();
        if (unavailable.startTime() == null || unavailable.endTime() == null
                || !unavailable.startTime().isBefore(unavailable.endTime())) {
            throw new IllegalArgumentException("La période d'indisponibilité est invalide.");
        }
        scheduleDao.insertUnavailability(unavailable);
    }

    public void deleteUnavailability(int id) throws SQLException {
        UserSession.getInstance().requireAdmin();
        scheduleDao.deleteUnavailability(id);
    }

    public void validateAppointment(String matricule, LocalDateTime start, int excludeId)
            throws SQLException {
        validateAppointment(null, matricule, start, excludeId);
    }

    public void validateAppointment(
            Connection connection, String matricule, LocalDateTime start, int excludeId)
            throws SQLException {
        if (matricule == null || matricule.isBlank()) {
            throw new IllegalArgumentException("Médecin requis.");
        }
        if (start == null) {
            throw new IllegalArgumentException("Date et heure requises.");
        }

        LocalDateTime end = start.plus(APPOINTMENT_DURATION);
        int dayOfWeek = start.toLocalDate().getDayOfWeek().getValue();
        LocalTime appointmentStart = start.toLocalTime();
        LocalTime appointmentEnd = end.toLocalTime();

        List<DoctorSchedulePeriod> periods =
                connection == null
                        ? scheduleDao.findPeriods(matricule, dayOfWeek)
                        : scheduleDao.findPeriods(connection, matricule, dayOfWeek);
        List<DoctorSchedulePeriod> workingPeriods = periods.stream()
                .filter(p -> p.periodType() == DoctorSchedulePeriod.PeriodType.WORK)
                .toList();
        boolean insideWorkingPeriod = workingPeriods.isEmpty()
                || workingPeriods.stream()
                .anyMatch(p -> !appointmentStart.isBefore(p.startTime())
                        && !appointmentEnd.isAfter(p.endTime()));
        if (!insideWorkingPeriod) {
            throw new IllegalArgumentException(
                    "Le rendez-vous est en dehors des heures de travail du médecin.");
        }

        for (DoctorSchedulePeriod period : periods) {
            if (period.periodType() == DoctorSchedulePeriod.PeriodType.BREAK
                    && overlapsOnDay(appointmentStart, APPOINTMENT_DURATION,
                    period.startTime(), period.endTime())) {
                throw new IllegalArgumentException(
                        "Le rendez-vous chevauche une pause du médecin.");
            }
        }

        List<DoctorUnavailability> unavailability = connection == null
                ? scheduleDao.findUnavailability(matricule, start.toLocalDate())
                : scheduleDao.findUnavailability(
                        connection, matricule, start.toLocalDate());
        for (DoctorUnavailability unavailable : unavailability) {
            if (overlapsOnDay(appointmentStart, APPOINTMENT_DURATION,
                    unavailable.startTime(), unavailable.endTime())) {
                throw new IllegalArgumentException(
                        "Le médecin est indisponible : "
                                + (unavailable.reason() == null
                                ? unavailable.kind() : unavailable.reason()));
            }
        }

        boolean overlaps = connection == null
                ? rendezVousDao.hasOverlappingAppointment(matricule, start, end, excludeId)
                : rendezVousDao.hasOverlappingAppointment(
                        connection, matricule, start, end, excludeId);
        if (overlaps) {
            throw new IllegalArgumentException(
                    "Le médecin a déjà un rendez-vous qui chevauche cet horaire.");
        }
    }

    private boolean overlapsOnDay(
            LocalTime appointmentStart,
            Duration appointmentDuration,
            LocalTime unavailableStart,
            LocalTime unavailableEnd) {
        long startMinute = appointmentStart.toSecondOfDay() / 60L;
        long endMinute = startMinute + appointmentDuration.toMinutes();
        long blockedStart = unavailableStart.toSecondOfDay() / 60L;
        long blockedEnd = unavailableEnd.toSecondOfDay() / 60L;
        return startMinute < blockedEnd && endMinute > blockedStart;
    }

    private void validatePeriod(DoctorSchedulePeriod period) {
        if (period.matriculeMedecin() == null || period.matriculeMedecin().isBlank()) {
            throw new IllegalArgumentException("Médecin requis.");
        }
        if (period.dayOfWeek() < 1 || period.dayOfWeek() > 7) {
            throw new IllegalArgumentException("Jour de la semaine invalide.");
        }
        if (period.startTime() == null || period.endTime() == null
                || !period.startTime().isBefore(period.endTime())) {
            throw new IllegalArgumentException("Les heures de la période sont invalides.");
        }
    }
}

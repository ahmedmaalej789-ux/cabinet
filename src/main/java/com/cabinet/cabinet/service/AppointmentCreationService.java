package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Patient;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

public class AppointmentCreationService {
    private final PatientDAO patientDao;
    private final RendezVousDAO appointmentDao;
    private final DoctorScheduleService scheduleService;
    private final AuditService auditService;

    public AppointmentCreationService() {
        this(new PatientDAO(), new RendezVousDAO(), new DoctorScheduleService(),
                new AuditService());
    }

    public AppointmentCreationService(
            PatientDAO patientDao,
            RendezVousDAO appointmentDao,
            DoctorScheduleService scheduleService) {
        this(patientDao, appointmentDao, scheduleService, new AuditService());
    }

    public AppointmentCreationService(
            PatientDAO patientDao,
            RendezVousDAO appointmentDao,
            DoctorScheduleService scheduleService,
            AuditService auditService) {
        this.patientDao = patientDao;
        this.appointmentDao = appointmentDao;
        this.scheduleService = scheduleService;
        this.auditService = auditService;
    }

    public int createWithNewPatient(
            String doctorId, Patient patient, LocalDateTime dateTime, String status)
            throws SQLException {
        UserSession.getInstance().requireAppointmentManagement();
        if ("Planifié".equals(status)) {
            scheduleService.validateAppointment(doctorId, dateTime, 0);
        }

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                patientDao.insert(connection, patient);
                auditService.record(connection, "CREATE", "PATIENT",
                        patient.getTelephone(), "Patient créé depuis la création d'un rendez-vous");
                int appointmentId = appointmentDao.insert(
                        connection, doctorId, patient.getTelephone(), dateTime, status);
                if (appointmentId <= 0) {
                    throw new SQLException("La création du rendez-vous n'a retourné aucun identifiant.");
                }
                auditService.record(connection, "CREATE", "APPOINTMENT",
                        Integer.toString(appointmentId), "Rendez-vous créé");
                connection.commit();
                return appointmentId;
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
}

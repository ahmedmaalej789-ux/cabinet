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

    public AppointmentCreationService() {
        this(new PatientDAO(), new RendezVousDAO(), new DoctorScheduleService());
    }

    public AppointmentCreationService(
            PatientDAO patientDao,
            RendezVousDAO appointmentDao,
            DoctorScheduleService scheduleService) {
        this.patientDao = patientDao;
        this.appointmentDao = appointmentDao;
        this.scheduleService = scheduleService;
    }

    public int createWithNewPatient(
            String doctorId, Patient patient, LocalDateTime dateTime, String status)
            throws SQLException {
        if ("Planifié".equals(status)) {
            scheduleService.validateAppointment(doctorId, dateTime, 0);
        }

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                patientDao.insert(connection, patient);
                int appointmentId = appointmentDao.insert(
                        connection, doctorId, patient.getTelephone(), dateTime, status);
                if (appointmentId <= 0) {
                    throw new SQLException("La création du rendez-vous n'a retourné aucun identifiant.");
                }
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

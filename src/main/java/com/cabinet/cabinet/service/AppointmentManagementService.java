package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.RendezVous;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

public class AppointmentManagementService {
    private final RendezVousDAO dao;
    private final AuditService auditService;

    public AppointmentManagementService() {
        this(new RendezVousDAO(), new AuditService());
    }

    public AppointmentManagementService(RendezVousDAO dao, AuditService auditService) {
        this.dao = dao;
        this.auditService = auditService;
    }

    public int create(String doctorId, String patientTelephone,
                      LocalDateTime dateTime, String status) throws SQLException {
        UserSession.getInstance().requireAppointmentManagement();
        final int[] createdId = new int[1];
        transaction(connection -> {
            createdId[0] = dao.insert(connection, doctorId, patientTelephone, dateTime, status);
            if (createdId[0] <= 0) throw new SQLException("Identifiant de rendez-vous manquant.");
            auditService.record(connection, "CREATE", "APPOINTMENT",
                    Integer.toString(createdId[0]), "Rendez-vous créé, statut : " + status);
        });
        return createdId[0];
    }

    public void update(int id, LocalDateTime dateTime, String status) throws SQLException {
        UserSession.getInstance().requireAppointmentManagement();
        transaction(connection -> {
            RendezVous previous = dao.findById(connection, id);
            if (previous == null) throw new IllegalArgumentException("Rendez-vous introuvable.");
            dao.update(connection, id, dateTime, status);
            String action = "Annulé".equals(status) ? "CANCEL" : "UPDATE";
            auditService.record(connection, action, "APPOINTMENT",
                    Integer.toString(id), "Date : " + previous.getDateHeure()
                            + " -> " + dateTime + " ; statut : "
                            + previous.getStatut() + " -> " + status);
        });
    }

    public void cancel(int id) throws SQLException {
        UserSession.getInstance().requireAppointmentManagement();
        transaction(connection -> {
            RendezVous appointment = dao.findById(connection, id);
            if (appointment == null) {
                throw new IllegalArgumentException("Rendez-vous introuvable.");
            }
            if ("Annulé".equals(appointment.getStatut())) {
                throw new IllegalStateException("Ce rendez-vous est déjà annulé.");
            }
            dao.cancel(connection, id);
            auditService.record(connection, "CANCEL", "APPOINTMENT",
                    Integer.toString(id), "Rendez-vous annulé, ancien statut : "
                            + appointment.getStatut());
        });
    }

    private void transaction(SqlWork operation) throws SQLException {
        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                operation.run(connection);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    @FunctionalInterface
    private interface SqlWork {
        void run(Connection connection) throws SQLException;
    }
}

package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.model.Medecin;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class DoctorManagementService {
    private final MedecinDAO dao;
    private final AuditService auditService;

    public DoctorManagementService() {
        this(new MedecinDAO(), new AuditService());
    }

    public DoctorManagementService(MedecinDAO dao, AuditService auditService) {
        this.dao = dao;
        this.auditService = auditService;
    }

    public List<Medecin> findAll(String keyword) throws SQLException {
        UserSession.getInstance().requireAdmin();
        return keyword == null || keyword.isBlank()
                ? dao.findAll() : dao.search(keyword.trim());
    }

    public void create(Medecin doctor) throws SQLException {
        UserSession.getInstance().requireAdmin();
        transaction(connection -> {
            dao.insert(connection, doctor);
            auditService.record(connection, "CREATE", "DOCTOR",
                    doctor.getMatricule(), "Médecin créé, spécialité : "
                            + doctor.getSpecialite());
        });
    }

    public void update(Medecin doctor) throws SQLException {
        UserSession.getInstance().requireAdmin();
        transaction(connection -> {
            dao.update(connection, doctor);
            auditService.record(connection, "UPDATE", "DOCTOR",
                    doctor.getMatricule(), "Informations du médecin modifiées");
        });
    }

    public void delete(String doctorId) throws SQLException {
        UserSession.getInstance().requireAdmin();
        transaction(connection -> {
            dao.delete(connection, doctorId);
            auditService.record(connection, "DELETE", "DOCTOR",
                    doctorId, "Médecin supprimé");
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

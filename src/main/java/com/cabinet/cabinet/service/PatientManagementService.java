package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.model.Patient;

import java.sql.Connection;
import java.sql.SQLException;

public class PatientManagementService {
    private final PatientDAO dao;
    private final AuditService auditService;

    public PatientManagementService() {
        this(new PatientDAO(), new AuditService());
    }

    public PatientManagementService(PatientDAO dao, AuditService auditService) {
        this.dao = dao;
        this.auditService = auditService;
    }

    public java.util.List<Patient> findAll() throws SQLException {
        UserSession.getInstance().requirePatientAdministration();
        return dao.findAll();
    }

    public java.util.List<Patient> search(String keyword) throws SQLException {
        UserSession.getInstance().requirePatientAdministration();
        if (keyword == null || keyword.isBlank()) return dao.findAll();
        return dao.search(keyword.trim());
    }

    public void create(Patient patient) throws SQLException {
        UserSession.getInstance().requirePatientAdministration();
        transaction(connection -> {
            dao.insert(connection, patient);
            auditService.record(connection, "CREATE", "PATIENT",
                    patient.getTelephone(), "Patient créé");
        });
    }

    public void update(Patient patient) throws SQLException {
        UserSession.getInstance().requirePatientAdministration();
        transaction(connection -> {
            dao.update(connection, patient);
            auditService.record(connection, "UPDATE", "PATIENT",
                    patient.getTelephone(), "Informations administratives modifiées");
        });
    }

    public void delete(String telephone) throws SQLException {
        UserSession.getInstance().requirePatientAdministration();
        transaction(connection -> {
            dao.delete(connection, telephone);
            auditService.record(connection, "DELETE", "PATIENT",
                    telephone, "Patient supprimé");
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

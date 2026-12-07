package com.cabinet.cabinet.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class V004ClinicalRecordsAndAuditMigration implements Migration {
    @Override public String version() { return "004"; }

    @Override public String description() {
        return "Add clinical records, prescriptions, doctor accounts and audit history";
    }

    @Override public String checksum() {
        return "v4|clinical-records|prescriptions|doctor-role|audit-log";
    }

    @Override
    public void apply(Connection connection) throws SQLException {
        addColumnIfMissing(connection, "utilisateur", "matricule_medecin",
                "ALTER TABLE utilisateur ADD COLUMN matricule_medecin VARCHAR(20) NULL");
        createForeignKeyIfMissing(connection, "utilisateur", "fk_user_doctor",
                "ALTER TABLE utilisateur ADD CONSTRAINT fk_user_doctor "
                        + "FOREIGN KEY (matricule_medecin) REFERENCES medecin(matricule) "
                        + "ON UPDATE CASCADE ON DELETE SET NULL");

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS patient_medical_record ("
                            + "telephone_patient VARCHAR(20) NOT NULL PRIMARY KEY, "
                            + "blood_group VARCHAR(5) NULL, "
                            + "known_allergies TEXT NULL, "
                            + "chronic_diseases TEXT NULL, "
                            + "medical_history TEXT NULL, "
                            + "clinical_observations TEXT NULL, "
                            + "updated_by INT NULL, "
                            + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP "
                            + "ON UPDATE CURRENT_TIMESTAMP, "
                            + "CONSTRAINT fk_record_patient FOREIGN KEY (telephone_patient) "
                            + "REFERENCES patient(telephone) ON UPDATE CASCADE ON DELETE RESTRICT, "
                            + "CONSTRAINT fk_record_updated_by FOREIGN KEY (updated_by) "
                            + "REFERENCES utilisateur(id) ON DELETE SET NULL"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS consultation ("
                            + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                            + "telephone_patient VARCHAR(20) NOT NULL, "
                            + "matricule_medecin VARCHAR(20) NOT NULL, "
                            + "appointment_id INT NULL, "
                            + "consultation_date DATETIME NOT NULL, "
                            + "diagnosis TEXT NOT NULL, "
                            + "clinical_notes TEXT NULL, "
                            + "treatment_recommendations TEXT NULL, "
                            + "follow_up_instructions TEXT NULL, "
                            + "created_by INT NULL, "
                            + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                            + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP "
                            + "ON UPDATE CURRENT_TIMESTAMP, "
                            + "CONSTRAINT fk_consultation_patient FOREIGN KEY (telephone_patient) "
                            + "REFERENCES patient(telephone) ON UPDATE CASCADE ON DELETE RESTRICT, "
                            + "CONSTRAINT fk_consultation_doctor FOREIGN KEY (matricule_medecin) "
                            + "REFERENCES medecin(matricule) ON UPDATE CASCADE ON DELETE RESTRICT, "
                            + "CONSTRAINT fk_consultation_appointment FOREIGN KEY (appointment_id) "
                            + "REFERENCES rendez_vous(id) ON DELETE SET NULL, "
                            + "CONSTRAINT fk_consultation_creator FOREIGN KEY (created_by) "
                            + "REFERENCES utilisateur(id) ON DELETE SET NULL, "
                            + "UNIQUE KEY uq_consultation_appointment (appointment_id), "
                            + "KEY idx_consultation_patient_date "
                            + "(telephone_patient, consultation_date), "
                            + "KEY idx_consultation_doctor_date "
                            + "(matricule_medecin, consultation_date)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS prescription ("
                            + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                            + "reference VARCHAR(40) NOT NULL UNIQUE, "
                            + "consultation_id BIGINT NOT NULL, "
                            + "telephone_patient VARCHAR(20) NOT NULL, "
                            + "matricule_medecin VARCHAR(20) NOT NULL, "
                            + "created_by INT NULL, "
                            + "amends_prescription_id BIGINT NULL, "
                            + "issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                            + "general_instructions TEXT NULL, "
                            + "status VARCHAR(20) NOT NULL DEFAULT 'ISSUED', "
                            + "CONSTRAINT fk_prescription_consultation FOREIGN KEY (consultation_id) "
                            + "REFERENCES consultation(id) ON DELETE RESTRICT, "
                            + "CONSTRAINT fk_prescription_patient FOREIGN KEY (telephone_patient) "
                            + "REFERENCES patient(telephone) ON UPDATE CASCADE ON DELETE RESTRICT, "
                            + "CONSTRAINT fk_prescription_doctor FOREIGN KEY (matricule_medecin) "
                            + "REFERENCES medecin(matricule) ON UPDATE CASCADE ON DELETE RESTRICT, "
                            + "CONSTRAINT fk_prescription_creator FOREIGN KEY (created_by) "
                            + "REFERENCES utilisateur(id) ON DELETE SET NULL, "
                            + "CONSTRAINT fk_prescription_amends FOREIGN KEY (amends_prescription_id) "
                            + "REFERENCES prescription(id) ON DELETE RESTRICT, "
                            + "CONSTRAINT chk_prescription_status "
                            + "CHECK (status IN ('ISSUED','AMENDED','CANCELLED')), "
                            + "KEY idx_prescription_patient_date (telephone_patient, issued_at), "
                            + "KEY idx_prescription_consultation (consultation_id)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS prescription_item ("
                            + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                            + "prescription_id BIGINT NOT NULL, "
                            + "medication_name VARCHAR(200) NOT NULL, "
                            + "dosage VARCHAR(120) NOT NULL, "
                            + "frequency VARCHAR(200) NOT NULL, "
                            + "duration VARCHAR(120) NOT NULL, "
                            + "route VARCHAR(100) NOT NULL, "
                            + "instructions TEXT NULL, "
                            + "CONSTRAINT fk_prescription_item FOREIGN KEY (prescription_id) "
                            + "REFERENCES prescription(id) ON DELETE RESTRICT, "
                            + "KEY idx_prescription_item_parent (prescription_id)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS audit_log ("
                            + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                            + "user_id INT NULL, "
                            + "username VARCHAR(50) NOT NULL, "
                            + "action_type VARCHAR(60) NOT NULL, "
                            + "entity_type VARCHAR(60) NOT NULL, "
                            + "entity_id VARCHAR(100) NULL, "
                            + "details TEXT NULL, "
                            + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                            + "CONSTRAINT fk_audit_user FOREIGN KEY (user_id) "
                            + "REFERENCES utilisateur(id) ON DELETE SET NULL, "
                            + "KEY idx_audit_created (created_at, id), "
                            + "KEY idx_audit_user_created (username, created_at), "
                            + "KEY idx_audit_action_created (action_type, created_at), "
                            + "KEY idx_audit_entity_created (entity_type, created_at)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        }
    }

    private void addColumnIfMissing(
            Connection connection, String table, String column, String ddl)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? "
                        + "AND COLUMN_NAME = ?")) {
            statement.setString(1, table);
            statement.setString(2, column);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) return;
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(ddl);
        }
    }

    private void createForeignKeyIfMissing(
            Connection connection, String table, String constraint, String ddl)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS "
                        + "WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = ? "
                        + "AND CONSTRAINT_NAME = ?")) {
            statement.setString(1, table);
            statement.setString(2, constraint);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) return;
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(ddl);
        }
    }
}

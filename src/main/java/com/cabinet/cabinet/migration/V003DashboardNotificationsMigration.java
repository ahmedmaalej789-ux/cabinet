package com.cabinet.cabinet.migration;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public final class V003DashboardNotificationsMigration implements Migration {
    private static final String CHECKSUM =
            "v3|patient-created-at|app_notification";

    @Override public String version() { return "003"; }
    @Override public String description() {
        return "Add patient registration date and application notifications";
    }
    @Override public String checksum() { return CHECKSUM; }

    @Override
    public void apply(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            try {
                statement.executeUpdate(
                        "ALTER TABLE patient ADD COLUMN created_at "
                                + "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
            } catch (SQLException e) {
                if (e.getErrorCode() != 1060) throw e;
            }
            createIndexIfMissing(connection, "idx_patient_created_at",
                    "patient", "created_at");

            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS app_notification ("
                            + "id INT AUTO_INCREMENT PRIMARY KEY, "
                            + "recipient_user_id INT NOT NULL, "
                            + "title VARCHAR(150) NOT NULL, "
                            + "message VARCHAR(1000) NOT NULL, "
                            + "notification_type VARCHAR(30) NOT NULL, "
                            + "related_appointment_id INT NULL, "
                            + "reminder_interval_minutes INT NULL, "
                            + "is_read BOOLEAN NOT NULL DEFAULT FALSE, "
                            + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                            + "read_at TIMESTAMP NULL, "
                            + "CONSTRAINT fk_notification_user FOREIGN KEY (recipient_user_id) "
                            + "REFERENCES utilisateur(id) ON DELETE CASCADE, "
                            + "CONSTRAINT fk_notification_appointment FOREIGN KEY (related_appointment_id) "
                            + "REFERENCES rendez_vous(id) ON DELETE CASCADE, "
                            + "UNIQUE KEY uq_notification_recipient_type_appointment_interval "
                            + "(recipient_user_id, notification_type, related_appointment_id, "
                            + "reminder_interval_minutes)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            createIndexIfMissing(connection, "idx_notification_recipient_read",
                    "app_notification", "recipient_user_id,is_read");
        }
    }

    private void createIndexIfMissing(Connection connection, String indexName,
                                      String tableName, String columns)
            throws SQLException {
        String sql = "SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? "
                + "AND INDEX_NAME = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, indexName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return;
            }
        }
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("CREATE INDEX " + indexName
                    + " ON " + tableName + "(" + columns + ")");
        }
    }
}

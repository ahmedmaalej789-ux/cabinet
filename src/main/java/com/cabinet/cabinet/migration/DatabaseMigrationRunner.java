package com.cabinet.cabinet.migration;

import com.cabinet.cabinet.dao.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class DatabaseMigrationRunner {
    private final List<Migration> migrations;

    public DatabaseMigrationRunner() {
        this(List.of(
                new V001InitialMetadataMigration(),
                new V002DoctorSchedulesMigration(),
                new V003DashboardNotificationsMigration(),
                new V004ClinicalRecordsAndAuditMigration()));
    }

    DatabaseMigrationRunner(List<Migration> migrations) {
        List<Migration> ordered = new ArrayList<>(migrations);
        ordered.sort(Comparator.comparing(Migration::version));
        this.migrations = List.copyOf(ordered);
    }

    public void run() throws SQLException {
        try (Connection connection = DBConnection.getConnection()) {
            ensureHistoryTable(connection);
            ensureLegacyUserTable(connection);

            for (Migration migration : migrations) {
                runMigration(connection, migration);
            }
        }
    }

    private void ensureLegacyUserTable(Connection connection) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS utilisateur ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, "
                + "username VARCHAR(50) NOT NULL UNIQUE, "
                + "password_hash VARCHAR(100) NOT NULL, "
                + "nom_complet VARCHAR(100), "
                + "role VARCHAR(30) NOT NULL DEFAULT 'SECRETARY'"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private void ensureHistoryTable(Connection connection) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS schema_migrations ("
                + "version VARCHAR(20) NOT NULL PRIMARY KEY, "
                + "description VARCHAR(255) NOT NULL, "
                + "checksum VARCHAR(255) NOT NULL, "
                + "success BOOLEAN NOT NULL DEFAULT TRUE, "
                + "applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "error_message TEXT NULL"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private void runMigration(Connection connection, Migration migration) throws SQLException {
        MigrationRecord record = findRecord(connection, migration.version());
        if (record != null) {
            if (record.success) {
                if (!record.checksum.equals(migration.checksum())) {
                    throw new MigrationException(
                            "Checksum migration mismatch pour la version " + migration.version());
                }
                return;
            }
            // A failed migration is retried. The previous failed row is replaced after success.
        }

        boolean originalAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            migration.apply(connection);

            String upsert = "INSERT INTO schema_migrations "
                    + "(version, description, checksum, success, applied_at, error_message) "
                    + "VALUES (?, ?, ?, TRUE, CURRENT_TIMESTAMP, NULL) "
                    + "ON DUPLICATE KEY UPDATE description = VALUES(description), "
                    + "checksum = VALUES(checksum), success = TRUE, "
                    + "applied_at = CURRENT_TIMESTAMP, error_message = NULL";
            try (PreparedStatement ps = connection.prepareStatement(upsert)) {
                ps.setString(1, migration.version());
                ps.setString(2, migration.description());
                ps.setString(3, migration.checksum());
                ps.executeUpdate();
            }

            connection.commit();
        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            try {
                recordFailure(connection, migration, e);
            } catch (SQLException recordingFailure) {
                e.addSuppressed(recordingFailure);
            }
            if (e instanceof SQLException sqlException) {
                throw new MigrationException(
                        "Migration " + migration.version() + " echoue: " + migration.description(),
                        sqlException);
            }
            throw new MigrationException(
                    "Migration " + migration.version() + " echoue: " + migration.description());
        } finally {
            try {
                connection.setAutoCommit(originalAutoCommit);
            } catch (SQLException restoreFailure) {
                throw new MigrationException(
                        "Impossible de restaurer l'etat de transaction apres migration",
                        restoreFailure);
            }
        }
    }

    private MigrationRecord findRecord(Connection connection, String version) throws SQLException {
        String sql = "SELECT checksum, success FROM schema_migrations WHERE version = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, version);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new MigrationRecord(rs.getString("checksum"), rs.getBoolean("success"));
            }
        }
    }

    private void recordFailure(Connection connection, Migration migration, Throwable failure)
            throws SQLException {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ignored) {
        }

        String sql = "INSERT INTO schema_migrations "
                + "(version, description, checksum, success, applied_at, error_message) "
                + "VALUES (?, ?, ?, FALSE, CURRENT_TIMESTAMP, ?) "
                + "ON DUPLICATE KEY UPDATE description = VALUES(description), "
                + "checksum = VALUES(checksum), success = FALSE, "
                + "applied_at = CURRENT_TIMESTAMP, error_message = VALUES(error_message)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, migration.version());
            ps.setString(2, migration.description());
            ps.setString(3, migration.checksum());
            ps.setString(4, truncate(failure.getMessage(), 4000));
            ps.executeUpdate();
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private record MigrationRecord(String checksum, boolean success) {
    }
}

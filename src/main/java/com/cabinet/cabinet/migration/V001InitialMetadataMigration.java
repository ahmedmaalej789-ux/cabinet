package com.cabinet.cabinet.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class V001InitialMetadataMigration implements Migration {
    private static final String CHECKSUM =
            "v1|validate-core-tables|patient;medecin;rendez_vous";

    @Override
    public String version() {
        return "001";
    }

    @Override
    public String description() {
        return "Validate existing core database tables";
    }

    @Override
    public String checksum() {
        return CHECKSUM;
    }

    @Override
    public void apply(Connection connection) throws SQLException {
        Map<String, String[]> requiredColumns = new LinkedHashMap<>();
        requiredColumns.put("patient",
                new String[]{"telephone", "nom", "prenom", "date_naissance"});
        requiredColumns.put("medecin",
                new String[]{"matricule", "nom", "prenom", "specialite", "telephone"});
        requiredColumns.put("rendez_vous",
                new String[]{"id", "matricule_medecin", "telephone_patient", "date_heure", "statut"});

        for (Map.Entry<String, String[]> table : requiredColumns.entrySet()) {
            requireTable(connection, table.getKey());
            for (String column : table.getValue()) {
                requireColumn(connection, table.getKey(), column);
            }
        }
    }

    private void requireTable(Connection connection, String tableName) throws SQLException {
        String sql = "SELECT 1 FROM INFORMATION_SCHEMA.TABLES "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Migration 001 incompatible: table requise introuvable: " + tableName);
                }
            }
        }
    }

    private void requireColumn(Connection connection, String tableName, String columnName)
            throws SQLException {
        String sql = "SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Migration 001 incompatible: colonne requise introuvable: "
                            + tableName + "." + columnName);
                }
            }
        }
    }
}

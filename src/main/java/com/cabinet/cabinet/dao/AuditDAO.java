package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.AuditEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AuditDAO {
    public void insert(
            Integer userId, String username, String action, String entityType,
            String entityId, String details) throws SQLException {
        try (Connection connection = DBConnection.getConnection()) {
            insert(connection, userId, username, action, entityType, entityId, details);
        }
    }

    public void insert(
            Connection connection, Integer userId, String username, String action,
            String entityType, String entityId, String details) throws SQLException {
        String sql = "INSERT INTO audit_log "
                + "(user_id, username, action_type, entity_type, entity_id, details) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (userId == null) statement.setNull(1, java.sql.Types.INTEGER);
            else statement.setInt(1, userId);
            statement.setString(2, username);
            statement.setString(3, action);
            statement.setString(4, entityType);
            statement.setString(5, entityId);
            statement.setString(6, details);
            statement.executeUpdate();
        }
    }

    public List<AuditEntry> find(
            String username, String action, String entity, LocalDate from, LocalDate to,
            int limit, int offset) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, username, action_type, entity_type, entity_id, "
                        + "details, created_at FROM audit_log WHERE 1=1");
        List<Object> parameters = new ArrayList<>();
        appendLike(sql, parameters, "username", username);
        appendExact(sql, parameters, "action_type", action);
        appendExact(sql, parameters, "entity_type", entity);
        if (from != null) {
            sql.append(" AND created_at >= ?");
            parameters.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            sql.append(" AND created_at < ?");
            parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?");
        parameters.add(limit);
        parameters.add(offset);

        List<AuditEntry> entries = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    int userIdValue = result.getInt("user_id");
                    Integer userId = result.wasNull() ? null : userIdValue;
                    entries.add(new AuditEntry(
                            result.getLong("id"), userId,
                            result.getString("username"),
                            result.getString("action_type"),
                            result.getString("entity_type"),
                            result.getString("entity_id"),
                            result.getString("details"),
                            result.getTimestamp("created_at").toLocalDateTime()));
                }
            }
        }
        return entries;
    }

    public long count(
            String username, String action, String entity, LocalDate from, LocalDate to)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM audit_log WHERE 1=1");
        List<Object> parameters = new ArrayList<>();
        appendLike(sql, parameters, "username", username);
        appendExact(sql, parameters, "action_type", action);
        appendExact(sql, parameters, "entity_type", entity);
        if (from != null) {
            sql.append(" AND created_at >= ?");
            parameters.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            sql.append(" AND created_at < ?");
            parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong(1) : 0;
            }
        }
    }

    private void appendLike(
            StringBuilder sql, List<Object> parameters, String column, String value) {
        if (value != null && !value.isBlank()) {
            sql.append(" AND ").append(column).append(" LIKE ?");
            parameters.add("%" + value.trim() + "%");
        }
    }

    private void appendExact(
            StringBuilder sql, List<Object> parameters, String column, String value) {
        if (value != null && !value.isBlank()) {
            sql.append(" AND ").append(column).append(" = ?");
            parameters.add(value.trim());
        }
    }

    private void bind(PreparedStatement statement, List<Object> parameters)
            throws SQLException {
        for (int i = 0; i < parameters.size(); i++) {
            Object value = parameters.get(i);
            if (value instanceof Timestamp timestamp) {
                statement.setTimestamp(i + 1, timestamp);
            } else if (value instanceof Integer integer) {
                statement.setInt(i + 1, integer);
            } else {
                statement.setString(i + 1, value.toString());
            }
        }
    }
}

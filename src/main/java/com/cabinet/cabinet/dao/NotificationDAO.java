package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.NotificationRecord;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class NotificationDAO {
    public void insert(NotificationRecord notification) throws SQLException {
        if (notification.relatedAppointmentId() != null) {
            try (Connection c = DBConnection.getConnection();
                 PreparedStatement ps = c.prepareStatement(
                         "SELECT COUNT(*) FROM app_notification "
                                 + "WHERE recipient_user_id = ? "
                                 + "AND notification_type = ? "
                                 + "AND related_appointment_id = ? "
                                 + "AND reminder_interval_minutes IS NULL")) {
                ps.setInt(1, notification.recipientUserId());
                ps.setString(2, notification.type());
                ps.setInt(3, notification.relatedAppointmentId());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) return;
                }
            }
        }
        String sql = "INSERT IGNORE INTO app_notification "
                + "(recipient_user_id, title, message, notification_type, "
                + "related_appointment_id, reminder_interval_minutes, is_read, created_at) "
                + "VALUES (?, ?, ?, ?, ?, NULL, FALSE, CURRENT_TIMESTAMP)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, notification.recipientUserId());
            ps.setString(2, notification.title());
            ps.setString(3, notification.message());
            ps.setString(4, notification.type());
            if (notification.relatedAppointmentId() == null) ps.setNull(5, Types.INTEGER);
            else ps.setInt(5, notification.relatedAppointmentId());
            ps.executeUpdate();
        }
    }

    public void insertReminder(int recipientUserId, int appointmentId,
                               int intervalMinutes, String title, String message)
            throws SQLException {
        String sql = "INSERT IGNORE INTO app_notification "
                + "(recipient_user_id, title, message, notification_type, "
                + "related_appointment_id, reminder_interval_minutes, is_read, created_at) "
                + "VALUES (?, ?, ?, 'REMINDER', ?, ?, FALSE, CURRENT_TIMESTAMP)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipientUserId);
            ps.setString(2, title);
            ps.setString(3, message);
            ps.setInt(4, appointmentId);
            ps.setInt(5, intervalMinutes);
            ps.executeUpdate();
        }
    }

    public List<NotificationRecord> findForUser(int recipientUserId) throws SQLException {
        String sql = "SELECT id, recipient_user_id, title, message, notification_type, "
                + "related_appointment_id, is_read, created_at "
                + "FROM app_notification WHERE recipient_user_id = ? "
                + "ORDER BY created_at DESC";
        List<NotificationRecord> result = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipientUserId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp created = rs.getTimestamp("created_at");
                    result.add(new NotificationRecord(
                            rs.getInt("id"),
                            rs.getInt("recipient_user_id"),
                            rs.getString("title"),
                            rs.getString("message"),
                            rs.getString("notification_type"),
                            rs.getObject("related_appointment_id") == null
                                    ? null : rs.getInt("related_appointment_id"),
                            rs.getBoolean("is_read"),
                            created == null ? null : created.toLocalDateTime()));
                }
            }
        }
        return result;
    }

    public int countUnread(int recipientUserId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM app_notification "
                             + "WHERE recipient_user_id = ? AND is_read = FALSE")) {
            ps.setInt(1, recipientUserId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void markRead(int notificationId, int recipientUserId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE app_notification SET is_read = TRUE, read_at = CURRENT_TIMESTAMP "
                             + "WHERE id = ? AND recipient_user_id = ?")) {
            ps.setInt(1, notificationId);
            ps.setInt(2, recipientUserId);
            ps.executeUpdate();
        }
    }

    public void markAllRead(int recipientUserId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE app_notification SET is_read = TRUE, read_at = CURRENT_TIMESTAMP "
                             + "WHERE recipient_user_id = ? AND is_read = FALSE")) {
            ps.setInt(1, recipientUserId);
            ps.executeUpdate();
        }
    }

    public List<Integer> findUserIds() throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT id FROM utilisateur");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) ids.add(rs.getInt(1));
        }
        return ids;
    }

    public List<ReminderAppointment> findAppointmentsForReminders() throws SQLException {
        String sql = "SELECT r.id, r.date_heure, r.statut, "
                + "p.nom, p.prenom, m.nom, m.prenom "
                + "FROM rendez_vous r "
                + "JOIN patient p ON p.telephone = r.telephone_patient "
                + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                + "WHERE r.statut = 'Planifié' "
                + "AND r.date_heure > NOW() "
                + "AND r.date_heure <= DATE_ADD(NOW(), INTERVAL 24 HOUR)";
        List<ReminderAppointment> result = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new ReminderAppointment(
                        rs.getInt(1),
                        rs.getTimestamp(2).toLocalDateTime(),
                        rs.getString(3),
                        rs.getString(4) + " " + rs.getString(5),
                        rs.getString(6) + " " + rs.getString(7)));
            }
        }
        return result;
    }

    public record ReminderAppointment(
            int id,
            LocalDateTime dateTime,
            String status,
            String patientName,
            String doctorName) {}
}

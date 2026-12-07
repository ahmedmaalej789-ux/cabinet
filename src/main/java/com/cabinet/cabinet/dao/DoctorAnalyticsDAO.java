package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.DoctorPerformance;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DoctorAnalyticsDAO {
    public record ScheduleBlock(
            String doctorId, int dayOfWeek, LocalTime start, LocalTime end, String type) {}
    public record UnavailableBlock(
            String doctorId, LocalDate date, LocalTime start, LocalTime end, String kind) {}

    public List<DoctorPerformance> doctorPerformance(
            LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT m.matricule,m.nom,m.prenom,m.specialite,"
                        + "COUNT(r.id) AS total_count,"
                        + "COALESCE(SUM(r.statut='Effectué'),0) AS completed_count,"
                        + "COALESCE(SUM(r.statut='Annulé'),0) AS cancelled_count,"
                        + "COALESCE(SUM(r.statut='Planifié'),0) AS pending_count,"
                        + "COALESCE((SELECT COUNT(*) FROM consultation c "
                        + "WHERE c.matricule_medecin=m.matricule "
                        + "AND c.consultation_date>=? AND c.consultation_date<?),0) "
                        + "AS consultation_count "
                        + "FROM medecin m LEFT JOIN rendez_vous r "
                        + "ON r.matricule_medecin=m.matricule "
                        + "AND r.date_heure>=? AND r.date_heure<? WHERE 1=1");
        if (doctorId != null) sql.append(" AND m.matricule=?");
        if (specialty != null) sql.append(" AND m.specialite=?");
        sql.append(" GROUP BY m.matricule,m.nom,m.prenom,m.specialite "
                + "ORDER BY total_count DESC,m.nom,m.prenom");
        List<DoctorPerformance> rows = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            Timestamp start = Timestamp.valueOf(from.atStartOfDay());
            Timestamp end = Timestamp.valueOf(to.plusDays(1).atStartOfDay());
            statement.setTimestamp(1, start);
            statement.setTimestamp(2, end);
            statement.setTimestamp(3, start);
            statement.setTimestamp(4, end);
            int index = 5;
            if (doctorId != null) statement.setString(index++, doctorId);
            if (specialty != null) statement.setString(index, specialty);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    long total = result.getLong("total_count");
                    long completed = result.getLong("completed_count");
                    long cancelled = result.getLong("cancelled_count");
                    long pending = result.getLong("pending_count");
                    rows.add(new DoctorPerformance(
                            result.getString("matricule"),
                            result.getString("nom") + " " + result.getString("prenom"),
                            result.getString("specialite"), total, completed, cancelled, pending,
                            percentage(completed, total), percentage(cancelled, total),
                            result.getLong("consultation_count"), null));
                }
            }
        }
        return rows;
    }

    public Map<String, Long> appointmentsByStatus(
            LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        return appointmentAggregation(from, to, doctorId, specialty,
                "r.statut", "rendez-vous status");
    }

    public Map<String, Long> appointmentsBySpecialty(
            LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        String sql = "SELECT m.specialite AS bucket,COUNT(r.id) AS amount "
                + "FROM medecin m LEFT JOIN rendez_vous r "
                + "ON r.matricule_medecin=m.matricule AND r.date_heure>=? AND r.date_heure<? "
                + "WHERE 1=1" + (doctorId == null ? "" : " AND m.matricule=?")
                + (specialty == null ? "" : " AND m.specialite=?")
                + " GROUP BY m.specialite ORDER BY amount DESC";
        return queryAggregation(sql, from, to, doctorId, specialty);
    }

    public Map<String, Long> appointmentsByMonth(
            LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        String sql = "SELECT DATE_FORMAT(r.date_heure,'%Y-%m') AS bucket,COUNT(*) AS amount "
                + "FROM rendez_vous r JOIN medecin m "
                + "ON m.matricule=r.matricule_medecin "
                + "WHERE r.date_heure>=? AND r.date_heure<?"
                + (doctorId == null ? "" : " AND m.matricule=?")
                + (specialty == null ? "" : " AND m.specialite=?")
                + " GROUP BY DATE_FORMAT(r.date_heure,'%Y-%m') ORDER BY bucket";
        return queryAggregation(sql, from, to, doctorId, specialty);
    }

    public Map<String, Long> patientRegistrationsByMonth(LocalDate from, LocalDate to)
            throws SQLException {
        String sql = "SELECT DATE_FORMAT(created_at,'%Y-%m') AS bucket,COUNT(*) AS amount "
                + "FROM patient WHERE created_at>=? AND created_at<? "
                + "GROUP BY DATE_FORMAT(created_at,'%Y-%m') ORDER BY bucket";
        return queryAggregation(sql, from, to, null, null);
    }

    public List<ScheduleBlock> scheduleBlocks(String doctorId, String specialty)
            throws SQLException {
        String sql = "SELECT s.matricule_medecin,s.day_of_week,s.start_time,"
                + "s.end_time,s.period_type FROM doctor_schedule_period s "
                + "JOIN medecin m ON m.matricule=s.matricule_medecin WHERE 1=1"
                + (doctorId == null ? "" : " AND m.matricule=?")
                + (specialty == null ? "" : " AND m.specialite=?");
        List<ScheduleBlock> blocks = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindDoctorFilters(statement, doctorId, specialty);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Time start = result.getTime("start_time");
                    Time end = result.getTime("end_time");
                    blocks.add(new ScheduleBlock(result.getString("matricule_medecin"),
                            result.getInt("day_of_week"), start.toLocalTime(),
                            end.toLocalTime(), result.getString("period_type")));
                }
            }
        }
        return blocks;
    }

    public List<UnavailableBlock> unavailability(
            LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        String sql = "SELECT u.matricule_medecin,u.unavailable_date,u.start_time,"
                + "u.end_time,u.kind FROM doctor_unavailability u "
                + "JOIN medecin m ON m.matricule=u.matricule_medecin "
                + "WHERE u.unavailable_date>=? AND u.unavailable_date<=?"
                + (doctorId == null ? "" : " AND m.matricule=?")
                + (specialty == null ? "" : " AND m.specialite=?");
        List<UnavailableBlock> blocks = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(from));
            statement.setDate(2, Date.valueOf(to));
            bindDoctorFilters(statement, doctorId, specialty, 3);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    blocks.add(new UnavailableBlock(
                            result.getString("matricule_medecin"),
                            result.getDate("unavailable_date").toLocalDate(),
                            result.getTime("start_time").toLocalTime(),
                            result.getTime("end_time").toLocalTime(),
                            result.getString("kind")));
                }
            }
        }
        return blocks;
    }

    private Map<String, Long> appointmentAggregation(
            LocalDate from, LocalDate to, String doctorId, String specialty,
            String bucket, String ignoredAlias) throws SQLException {
        String sql = "SELECT " + bucket + " AS bucket,COUNT(*) AS amount "
                + "FROM rendez_vous r JOIN medecin m "
                + "ON m.matricule=r.matricule_medecin "
                + "WHERE r.date_heure>=? AND r.date_heure<?"
                + (doctorId == null ? "" : " AND m.matricule=?")
                + (specialty == null ? "" : " AND m.specialite=?")
                + " GROUP BY " + bucket + " ORDER BY bucket";
        return queryAggregation(sql, from, to, doctorId, specialty);
    }

    private Map<String, Long> queryAggregation(
            String sql, LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        Map<String, Long> values = new LinkedHashMap<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(from.atStartOfDay()));
            statement.setTimestamp(2, Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
            bindDoctorFilters(statement, doctorId, specialty);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) values.put(result.getString("bucket"),
                        result.getLong("amount"));
            }
        }
        return values;
    }

    private void bindDoctorFilters(
            PreparedStatement statement, String doctorId, String specialty) throws SQLException {
        bindDoctorFilters(statement, doctorId, specialty, 3);
    }

    private void bindDoctorFilters(
            PreparedStatement statement, String doctorId, String specialty, int startIndex)
            throws SQLException {
        int index = startIndex;
        if (doctorId != null) statement.setString(index++, doctorId);
        if (specialty != null) statement.setString(index, specialty);
    }

    private double percentage(long numerator, long denominator) {
        return denominator == 0 ? 0 : numerator * 100.0 / denominator;
    }
}

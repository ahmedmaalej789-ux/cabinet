package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.DashboardStats;

import java.sql.*;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

public class AnalyticsDAO {
    public DashboardStats getDashboard(LocalDate from, LocalDate to) throws SQLException {
        LocalDate start = from != null ? from : LocalDate.now().minusDays(29);
        LocalDate end = to != null ? to : LocalDate.now();
        int totalPatients = count("SELECT COUNT(*) FROM patient");
        int totalDoctors = count("SELECT COUNT(*) FROM medecin");
        int totalAppointments = count(
                "SELECT COUNT(*) FROM rendez_vous "
                        + "WHERE DATE(date_heure) BETWEEN ? AND ?",
                Date.valueOf(start), Date.valueOf(end));
        int today = count(
                "SELECT COUNT(*) FROM rendez_vous WHERE DATE(date_heure) = ?",
                Date.valueOf(LocalDate.now()));
        int upcoming = count(
                "SELECT COUNT(*) FROM rendez_vous "
                        + "WHERE statut = 'Planifié' AND date_heure >= NOW()");
        int completed = count(
                "SELECT COUNT(*) FROM rendez_vous "
                        + "WHERE statut = 'Effectué' "
                        + "AND DATE(date_heure) BETWEEN ? AND ?",
                Date.valueOf(start), Date.valueOf(end));
        int cancelled = count(
                "SELECT COUNT(*) FROM rendez_vous "
                        + "WHERE statut = 'Annulé' "
                        + "AND DATE(date_heure) BETWEEN ? AND ?",
                Date.valueOf(start), Date.valueOf(end));

        Map<String, Integer> statuses = grouped(
                "SELECT statut, COUNT(*) FROM rendez_vous "
                        + "WHERE DATE(date_heure) BETWEEN ? AND ? "
                        + "GROUP BY statut",
                Date.valueOf(start), Date.valueOf(end));
        Map<String, Integer> doctors = grouped(
                "SELECT CONCAT(m.nom, ' ', m.prenom), COUNT(*) "
                        + "FROM rendez_vous r JOIN medecin m "
                        + "ON m.matricule = r.matricule_medecin "
                        + "WHERE DATE(r.date_heure) BETWEEN ? AND ? "
                        + "GROUP BY m.matricule, m.nom, m.prenom "
                        + "ORDER BY COUNT(*) DESC",
                Date.valueOf(start), Date.valueOf(end));
        Map<String, Integer> specialties = grouped(
                "SELECT m.specialite, COUNT(*) "
                        + "FROM rendez_vous r JOIN medecin m "
                        + "ON m.matricule = r.matricule_medecin "
                        + "WHERE DATE(r.date_heure) BETWEEN ? AND ? "
                        + "GROUP BY m.specialite ORDER BY COUNT(*) DESC",
                Date.valueOf(start), Date.valueOf(end));
        Map<String, Integer> trends = grouped(
                "SELECT DATE_FORMAT(created_at, '%Y-%m'), COUNT(*) "
                        + "FROM patient "
                        + "WHERE DATE(created_at) BETWEEN ? AND ? "
                        + "GROUP BY DATE_FORMAT(created_at, '%Y-%m') "
                        + "ORDER BY MIN(created_at)",
                Date.valueOf(start), Date.valueOf(end));

        return new DashboardStats(
                totalPatients, totalDoctors, totalAppointments,
                today, upcoming, completed, cancelled,
                statuses, doctors, specialties, trends);
    }

    private int count(String sql, Object... parameters) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) ps.setObject(i + 1, parameters[i]);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private Map<String, Integer> grouped(
            String sql, Object... parameters) throws SQLException {
        Map<String, Integer> result = new LinkedHashMap<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) ps.setObject(i + 1, parameters[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), rs.getInt(2));
                }
            }
        }
        return result;
    }
}

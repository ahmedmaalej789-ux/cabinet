package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.AccueilOverview;
import com.cabinet.cabinet.model.RendezVous;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AccueilDAO {
    public AccueilOverview load(
            LocalDate today, LocalDateTime now, int unreadNotifications,
            boolean includeDoctorCount) throws SQLException {
        int todayCount = 0;
        int upcomingCount = 0;
        int completedCount = 0;
        int cancelledCount = 0;
        int doctorCount = 0;
        String doctorCountSelection = includeDoctorCount
                ? ", (SELECT COUNT(*) FROM medecin) AS total_doctors" : "";
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN date_heure >= ? AND date_heure < ? "
                + "THEN 1 ELSE 0 END), 0) AS today_count, "
                + "COALESCE(SUM(CASE WHEN statut = 'Planifié' AND date_heure >= ? "
                + "THEN 1 ELSE 0 END), 0) AS upcoming_count, "
                + "COALESCE(SUM(CASE WHEN statut = 'Effectué' THEN 1 ELSE 0 END), 0) "
                + "AS completed_count, "
                + "COALESCE(SUM(CASE WHEN statut = 'Annulé' THEN 1 ELSE 0 END), 0) "
                + "AS cancelled_count "
                + doctorCountSelection + " FROM rendez_vous";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(today.atStartOfDay()));
            statement.setTimestamp(2, Timestamp.valueOf(today.plusDays(1).atStartOfDay()));
            statement.setTimestamp(3, Timestamp.valueOf(now));
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    todayCount = result.getInt("today_count");
                    upcomingCount = result.getInt("upcoming_count");
                    completedCount = result.getInt("completed_count");
                    cancelledCount = result.getInt("cancelled_count");
                    if (includeDoctorCount) doctorCount = result.getInt("total_doctors");
                }
            }
        }

        List<RendezVous> todayUpcoming = findTodayUpcoming(today, now);
        return new AccueilOverview(todayCount, upcomingCount, completedCount,
                cancelledCount, unreadNotifications, doctorCount, todayUpcoming);
    }

    private List<RendezVous> findTodayUpcoming(LocalDate today, LocalDateTime now)
            throws SQLException {
        String sql = "SELECT r.id, r.matricule_medecin, r.telephone_patient, "
                + "r.date_heure, r.statut, m.nom AS m_nom, m.prenom AS m_prenom, "
                + "m.specialite, p.nom AS p_nom, p.prenom AS p_prenom "
                + "FROM rendez_vous r "
                + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                + "JOIN patient p ON p.telephone = r.telephone_patient "
                + "WHERE r.date_heure >= ? AND r.date_heure < ? "
                + "AND r.statut = 'Planifié' ORDER BY r.date_heure ASC LIMIT 6";
        List<RendezVous> appointments = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(now));
            statement.setTimestamp(2, Timestamp.valueOf(today.plusDays(1).atStartOfDay()));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    appointments.add(new RendezVous(
                            result.getInt("id"),
                            result.getString("matricule_medecin"),
                            result.getString("telephone_patient"),
                            result.getTimestamp("date_heure").toLocalDateTime(),
                            result.getString("statut"),
                            result.getString("m_nom") + " " + result.getString("m_prenom"),
                            result.getString("specialite"),
                            result.getString("p_nom") + " " + result.getString("p_prenom")));
                }
            }
        }
        return appointments;
    }
}

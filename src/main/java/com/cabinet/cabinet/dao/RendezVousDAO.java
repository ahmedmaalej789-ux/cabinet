package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.RendezVous;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class RendezVousDAO {

    private RendezVous map(ResultSet rs) throws SQLException {
        return new RendezVous(
                rs.getInt("id"),
                rs.getString("matricule_medecin"),
                rs.getString("telephone_patient"),
                rs.getTimestamp("date_heure").toLocalDateTime(),
                rs.getString("statut"),
                rs.getString("m_nom") + " " + rs.getString("m_prenom"),
                rs.getString("specialite"),
                rs.getString("p_nom") + " " + rs.getString("p_prenom"));
    }

    public RendezVous findById(int id) throws SQLException {
        String sql = "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                + "p.nom AS p_nom, p.prenom AS p_prenom "
                + "FROM rendez_vous r "
                + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                + "JOIN patient p ON p.telephone = r.telephone_patient "
                + "WHERE r.id = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public RendezVous findById(Connection connection, int id) throws SQLException {
        String sql = "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                + "p.nom AS p_nom, p.prenom AS p_prenom "
                + "FROM rendez_vous r "
                + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                + "JOIN patient p ON p.telephone = r.telephone_patient "
                + "WHERE r.id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? map(result) : null;
            }
        }
    }

    // statut = null -> all statuses; keyword searches doctor and patient name/phone
    public List<RendezVous> find(String statut, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                        + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                        + "p.nom AS p_nom, p.prenom AS p_prenom "
                        + "FROM rendez_vous r "
                        + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                        + "JOIN patient p ON p.telephone = r.telephone_patient WHERE 1=1 ");
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        if (statut != null && !statut.isBlank()) sql.append("AND r.statut = ? ");
        if (hasKeyword) {
            sql.append("AND (m.nom LIKE ? OR m.prenom LIKE ? OR p.nom LIKE ? "
                    + "OR p.prenom LIKE ? OR p.telephone LIKE ?) ");
        }
        sql.append("ORDER BY r.date_heure DESC");

        List<RendezVous> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (statut != null && !statut.isBlank()) ps.setString(i++, statut);
            if (hasKeyword) {
                String like = "%" + keyword.trim() + "%";
                for (int k = 0; k < 5; k++) ps.setString(i++, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    // Find all appointments for a patient (chronological / newest first)
    public List<RendezVous> findByPatient(String telephone) throws SQLException {
        String sql = "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                + "p.nom AS p_nom, p.prenom AS p_prenom "
                + "FROM rendez_vous r "
                + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                + "JOIN patient p ON p.telephone = r.telephone_patient "
                + "WHERE r.telephone_patient = ? "
                + "ORDER BY r.date_heure DESC";
        List<RendezVous> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, telephone);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public List<RendezVous> findByPatient(
            String telephone,
            LocalDate from,
            LocalDate to,
            String matriculeMedecin,
            String statut) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                        + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                        + "p.nom AS p_nom, p.prenom AS p_prenom "
                        + "FROM rendez_vous r "
                        + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                        + "JOIN patient p ON p.telephone = r.telephone_patient "
                        + "WHERE r.telephone_patient = ?");
        if (from != null) sql.append(" AND r.date_heure >= ?");
        if (to != null) sql.append(" AND r.date_heure < ?");
        if (matriculeMedecin != null && !matriculeMedecin.isBlank()) {
            sql.append(" AND r.matricule_medecin = ?");
        }
        if (statut != null && !statut.isBlank()) {
            sql.append(" AND r.statut = ?");
        }
        sql.append(" ORDER BY r.date_heure DESC");

        List<RendezVous> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            ps.setString(i++, telephone);
            if (from != null) ps.setTimestamp(i++, Timestamp.valueOf(from.atStartOfDay()));
            if (to != null) ps.setTimestamp(i++, Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
            if (matriculeMedecin != null && !matriculeMedecin.isBlank()) {
                ps.setString(i++, matriculeMedecin);
            }
            if (statut != null && !statut.isBlank()) {
                ps.setString(i++, statut);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    // Find appointments in date range (e.g. for weekly/daily calendar view)
    public List<RendezVous> findByDateRange(LocalDateTime start, LocalDateTime end, String matriculeMedecin, String statut) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                        + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                        + "p.nom AS p_nom, p.prenom AS p_prenom "
                        + "FROM rendez_vous r "
                        + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                        + "JOIN patient p ON p.telephone = r.telephone_patient "
                        + "WHERE r.date_heure >= ? AND r.date_heure <= ? ");
        if (matriculeMedecin != null && !matriculeMedecin.isBlank()) {
            sql.append("AND r.matricule_medecin = ? ");
        }
        if (statut != null && !statut.isBlank()) {
            sql.append("AND r.statut = ? ");
        }
        sql.append("ORDER BY r.date_heure ASC");

        List<RendezVous> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            ps.setTimestamp(i++, Timestamp.valueOf(start));
            ps.setTimestamp(i++, Timestamp.valueOf(end));
            if (matriculeMedecin != null && !matriculeMedecin.isBlank()) {
                ps.setString(i++, matriculeMedecin);
            }
            if (statut != null && !statut.isBlank()) {
                ps.setString(i++, statut);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    // True if this doctor already has a planned appointment at that time
    // (excludeId = id of the appointment being edited, or 0 when adding)
    public boolean medecinOccupe(String matricule, LocalDateTime dateHeure, int excludeId)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM rendez_vous "
                + "WHERE matricule_medecin = ? AND date_heure = ? "
                + "AND statut = 'Planifié' AND id <> ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, matricule);
            ps.setTimestamp(2, Timestamp.valueOf(dateHeure));
            ps.setInt(3, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    public boolean hasOverlappingAppointment(
            String matricule, LocalDateTime start, LocalDateTime end, int excludeId)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM rendez_vous "
                    + "WHERE matricule_medecin = ? "
                    + "AND statut = 'Planifié' "
                    + "AND date_heure < ? "
                    + "AND DATE_ADD(date_heure, INTERVAL 30 MINUTE) > ? "
                    + "AND id <> ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, matricule);
            ps.setTimestamp(2, Timestamp.valueOf(end));
            ps.setTimestamp(3, Timestamp.valueOf(start));
            ps.setInt(4, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    public boolean hasOverlappingAppointment(
            Connection connection,
            String matricule,
            LocalDateTime start,
            LocalDateTime end,
            int excludeId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM rendez_vous "
                + "WHERE matricule_medecin = ? "
                + "AND statut = 'Planifié' "
                + "AND date_heure < ? "
                + "AND DATE_ADD(date_heure, INTERVAL 30 MINUTE) > ? "
                + "AND id <> ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, matricule);
            ps.setTimestamp(2, Timestamp.valueOf(end));
            ps.setTimestamp(3, Timestamp.valueOf(start));
            ps.setInt(4, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }
    public int insert(String matricule, String telephone, LocalDateTime dateHeure, String statut)
            throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            return insert(c, matricule, telephone, dateHeure, statut);
        }
    }

    public int insert(Connection c, String matricule, String telephone,
                      LocalDateTime dateHeure, String statut) throws SQLException {
        String sql = "INSERT INTO rendez_vous (matricule_medecin, telephone_patient, date_heure, statut) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, matricule);
            ps.setString(2, telephone);
            ps.setTimestamp(3, Timestamp.valueOf(dateHeure));
            ps.setString(4, statut);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    // Modifier le statut ou la date
    public void update(int id, LocalDateTime dateHeure, String statut) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            update(c, id, dateHeure, statut);
        }
    }

    public void update(Connection c, int id, LocalDateTime dateHeure, String statut)
            throws SQLException {
        String sql = "UPDATE rendez_vous SET date_heure = ?, statut = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(dateHeure));
            ps.setString(2, statut);
            ps.setInt(3, id);
            ps.executeUpdate();
        }
    }

    public void updateRescheduled(
            Connection connection,
            int id,
            LocalDateTime expectedOriginal,
            LocalDateTime proposed) throws SQLException {
        String sql = "UPDATE rendez_vous SET date_heure = ? "
                + "WHERE id = ? AND date_heure = ? AND statut = 'Planifié'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(proposed));
            statement.setInt(2, id);
            statement.setTimestamp(3, Timestamp.valueOf(expectedOriginal));
            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Le rendez-vous a changé depuis le calcul de la recommandation.");
            }
        }
    }

    public void cancel(int id) throws SQLException {
        updateStatus(id, "Annulé");
    }

    public void cancel(Connection connection, int id) throws SQLException {
        updateStatus(connection, id, "Annulé");
    }

    public void updateStatus(int id, String statut) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            updateStatus(c, id, statut);
        }
    }

    public void updateStatus(Connection c, int id, String statut) throws SQLException {
        String sql = "UPDATE rendez_vous SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statut);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM rendez_vous WHERE id = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<RendezVous> findByMedecin(String matricule) throws SQLException {
        String sql = "SELECT r.id, r.matricule_medecin, r.telephone_patient, r.date_heure, r.statut, "
                + "m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, "
                + "p.nom AS p_nom, p.prenom AS p_prenom "
                + "FROM rendez_vous r "
                + "JOIN medecin m ON m.matricule = r.matricule_medecin "
                + "JOIN patient p ON p.telephone = r.telephone_patient "
                + "WHERE r.matricule_medecin = ? "
                + "ORDER BY r.date_heure";
        List<RendezVous> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, matricule);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public void updateDoctor(Connection c, int rdvId, String newMatricule) throws SQLException {
        String sql = "UPDATE rendez_vous SET matricule_medecin = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newMatricule);
            ps.setInt(2, rdvId);
            ps.executeUpdate();
        }
    }

    public void updateDoctor(int rdvId, String newMatricule) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            updateDoctor(c, rdvId, newMatricule);
        }
    }

    public int countTotalAppointments() throws SQLException {
        String sql = "SELECT COUNT(*) FROM rendez_vous";
        try (Connection c = DBConnection.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            if (rs.next()) return rs.getInt(1);
        }
        return 0;
    }

    public int countTodayAppointments() throws SQLException {
        LocalDate today = LocalDate.now();
        String sql = "SELECT COUNT(*) FROM rendez_vous WHERE DATE(date_heure) = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(today));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return 0;
    }

    public int countTodayByStatut(String statut) throws SQLException {
        LocalDate today = LocalDate.now();
        String sql = "SELECT COUNT(*) FROM rendez_vous WHERE DATE(date_heure) = ? AND statut = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(today));
            ps.setString(2, statut);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        return 0;
    }

    public List<RendezVous> findTodayAppointments() throws SQLException {
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.atTime(23, 59, 59);
        return findByDateRange(start, end, null, null);
    }
}

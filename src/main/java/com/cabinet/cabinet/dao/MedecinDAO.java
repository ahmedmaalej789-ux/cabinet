package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.Medecin;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MedecinDAO {

    private Medecin map(ResultSet rs) throws SQLException {
        return new Medecin(
                rs.getString("matricule"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("specialite"),
                rs.getString("telephone"));
    }

    // Afficher tous les médecins
    public List<Medecin> findAll() throws SQLException {
        List<Medecin> list = new ArrayList<>();
        String sql = "SELECT * FROM medecin ORDER BY nom, prenom";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    public Optional<Medecin> findByMatricule(String matricule) throws SQLException {
        String sql = "SELECT * FROM medecin WHERE matricule = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, matricule);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(map(rs));
            }
        }
        return Optional.empty();
    }

    // Rechercher par matricule, nom ou spécialité
    public List<Medecin> search(String keyword) throws SQLException {
        List<Medecin> list = new ArrayList<>();
        String sql = "SELECT * FROM medecin "
                + "WHERE matricule LIKE ? OR nom LIKE ? OR specialite LIKE ? "
                + "ORDER BY nom, prenom";
        String like = "%" + keyword + "%";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, like);
            ps.setString(2, like);
            ps.setString(3, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    // Ajouter
    public void insert(Medecin m) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            insert(c, m);
        }
    }

    public void insert(Connection c, Medecin m) throws SQLException {
        String sql = "INSERT INTO medecin (matricule, nom, prenom, specialite, telephone) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, m.getMatricule());
            ps.setString(2, m.getNom());
            ps.setString(3, m.getPrenom());
            ps.setString(4, m.getSpecialite());
            ps.setString(5, m.getTelephone());
            ps.executeUpdate();
        }
    }

    // Modifier (le matricule identifie le médecin et ne change pas)
    public void update(Medecin m) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            update(c, m);
        }
    }

    public void update(Connection c, Medecin m) throws SQLException {
        String sql = "UPDATE medecin SET nom = ?, prenom = ?, specialite = ?, telephone = ? "
                + "WHERE matricule = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, m.getNom());
            ps.setString(2, m.getPrenom());
            ps.setString(3, m.getSpecialite());
            ps.setString(4, m.getTelephone());
            ps.setString(5, m.getMatricule());
            ps.executeUpdate();
        }
    }

    // Supprimer
    public void delete(String matricule) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            delete(c, matricule);
        }
    }

    public void delete(Connection c, String matricule) throws SQLException {
        String sql = "DELETE FROM medecin WHERE matricule = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, matricule);
            ps.executeUpdate();
        }
    }

    public List<Medecin> findBySpecialite(String specialite) throws SQLException {
        List<Medecin> list = new ArrayList<>();
        String sql = "SELECT * FROM medecin WHERE LOWER(specialite) = LOWER(?) ORDER BY nom, prenom";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, specialite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    public int countTotal() throws SQLException {
        String sql = "SELECT COUNT(*) FROM medecin";
        try (Connection c = DBConnection.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            if (rs.next()) return rs.getInt(1);
        }
        return 0;
    }

    public List<String> findAllSpecialites() throws SQLException {
        List<String> list = new ArrayList<>();
        String sql = "SELECT DISTINCT specialite FROM medecin WHERE specialite IS NOT NULL AND specialite <> '' ORDER BY specialite";
        try (Connection c = DBConnection.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            while (rs.next()) {
                list.add(rs.getString(1));
            }
        }
        return list;
    }
}

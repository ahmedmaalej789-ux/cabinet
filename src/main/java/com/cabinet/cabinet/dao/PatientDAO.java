package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.Patient;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PatientDAO {

    private Patient map(ResultSet rs) throws SQLException {
        return new Patient(
                rs.getString("telephone"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getDate("date_naissance").toLocalDate());
    }

    public List<Patient> findAll() throws SQLException {
        List<Patient> list = new ArrayList<>();
        String sql = "SELECT * FROM patient ORDER BY nom, prenom";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    public Optional<Patient> findByTelephone(String telephone) throws SQLException {
        String sql = "SELECT * FROM patient WHERE telephone = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, telephone);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(map(rs));
            }
        }
        return Optional.empty();
    }

    // Rechercher par nom, prénom ou numéro de téléphone
    public List<Patient> search(String keyword) throws SQLException {
        List<Patient> list = new ArrayList<>();
        String sql = "SELECT * FROM patient "
                + "WHERE nom LIKE ? OR prenom LIKE ? OR telephone LIKE ? "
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

    public void insert(Patient p) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            insert(c, p);
        }
    }

    public void insert(Connection c, Patient p) throws SQLException {
        String sql = "INSERT INTO patient "
                + "(telephone, nom, prenom, date_naissance, created_at) "
                + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, p.getTelephone());
            ps.setString(2, p.getNom());
            ps.setString(3, p.getPrenom());
            ps.setDate(4, Date.valueOf(p.getDateNaissance()));
            ps.executeUpdate();
        }
    }

    // Le téléphone identifie le patient et ne change pas
    public void update(Patient p) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            update(c, p);
        }
    }

    public void update(Connection c, Patient p) throws SQLException {
        String sql = "UPDATE patient SET nom = ?, prenom = ?, date_naissance = ? WHERE telephone = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, p.getNom());
            ps.setString(2, p.getPrenom());
            ps.setDate(3, Date.valueOf(p.getDateNaissance()));
            ps.setString(4, p.getTelephone());
            ps.executeUpdate();
        }
    }

    public void delete(String telephone) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            delete(c, telephone);
        }
    }

    public void delete(Connection c, String telephone) throws SQLException {
        String sql = "DELETE FROM patient WHERE telephone = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, telephone);
            ps.executeUpdate();
        }
    }

    public int countTotal() throws SQLException {
        String sql = "SELECT COUNT(*) FROM patient";
        try (Connection c = DBConnection.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            if (rs.next()) return rs.getInt(1);
        }
        return 0;
    }
}

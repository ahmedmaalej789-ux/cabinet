package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UtilisateurDAO {

    public UtilisateurDAO() {
        initSchema();
    }

    private void initSchema() {
        try (Connection c = DBConnection.getConnection()) {
            // Create table if not exists
            String createSql = "CREATE TABLE IF NOT EXISTS utilisateur ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "username VARCHAR(50) NOT NULL UNIQUE, "
                    + "password_hash VARCHAR(100) NOT NULL, "
                    + "nom_complet VARCHAR(100), "
                    + "role VARCHAR(30) NOT NULL DEFAULT 'SECRETARY'"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
            try (Statement s = c.createStatement()) {
                s.executeUpdate(createSql);
            } catch (SQLException ignored) {
                // Table might already exist with different syntax or permissions
            }

            // Ensure columns exist (nom_complet, role)
            try (Statement s = c.createStatement()) {
                s.executeUpdate("ALTER TABLE utilisateur ADD COLUMN nom_complet VARCHAR(100)");
            } catch (SQLException ignored) {}

            try (Statement s = c.createStatement()) {
                s.executeUpdate("ALTER TABLE utilisateur ADD COLUMN role VARCHAR(30) DEFAULT 'SECRETARY'");
            } catch (SQLException ignored) {}

            // Seed default admin and secretary if table is empty
            String countSql = "SELECT COUNT(*) FROM utilisateur";
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery(countSql)) {
                if (rs.next() && rs.getInt(1) == 0) {
                    insertInternal(c, "admin", "admin", "Dr. Administrateur", Role.ADMIN);
                    insertInternal(c, "secretaire", "secretaire", "Secrétaire Médicale", Role.SECRETARY);
                }
            } catch (SQLException ignored) {}

        } catch (SQLException e) {
            // Log but don't prevent app startup if DB connection is deferred
            System.err.println("Database init warning: " + e.getMessage());
        }
    }

    private void insertInternal(Connection c, String username, String plainPassword, String nomComplet, Role role) throws SQLException {
        String sql = "INSERT INTO utilisateur (username, password_hash, nom_complet, role) VALUES (?, SHA2(?, 256), ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, plainPassword);
            ps.setString(3, nomComplet);
            ps.setString(4, role.name());
            ps.executeUpdate();
        }
    }

    // Authenticate and return full user object
    public Optional<Utilisateur> authenticateUser(String username, String password) throws SQLException {
        String sql = "SELECT id, username, nom_complet, role FROM utilisateur "
                + "WHERE username = ? AND password_hash = SHA2(?, 256)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("id");
                    String u = rs.getString("username");
                    String nom = rs.getString("nom_complet");
                    String roleStr = rs.getString("role");
                    Role role = Role.fromString(roleStr);
                    return Optional.of(new Utilisateur(id, u, nom, role));
                }
            }
        }
        return Optional.empty();
    }

    // Returns true if username + password match a row in the utilisateur table (compatibility)
    public boolean authenticate(String username, String password) throws SQLException {
        return authenticateUser(username, password).isPresent();
    }

    public List<Utilisateur> findAll() throws SQLException {
        List<Utilisateur> list = new ArrayList<>();
        String sql = "SELECT id, username, nom_complet, role FROM utilisateur ORDER BY username";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Utilisateur(
                        rs.getInt("id"),
                        rs.getString("username"),
                        rs.getString("nom_complet"),
                        Role.fromString(rs.getString("role"))
                ));
            }
        }
        return list;
    }

    public void insert(Utilisateur u, String plainPassword) throws SQLException {
        String sql = "INSERT INTO utilisateur (username, password_hash, nom_complet, role) VALUES (?, SHA2(?, 256), ?, ?)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getUsername().trim());
            ps.setString(2, plainPassword);
            ps.setString(3, u.getNomComplet() != null ? u.getNomComplet().trim() : u.getUsername());
            ps.setString(4, u.getRole() != null ? u.getRole().name() : Role.SECRETARY.name());
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    u.setId(gk.getInt(1));
                }
            }
        }
    }

    public void update(Utilisateur u, String newPlainPasswordOrNull) throws SQLException {
        if (newPlainPasswordOrNull != null && !newPlainPasswordOrNull.isBlank()) {
            String sql = "UPDATE utilisateur SET username = ?, password_hash = SHA2(?, 256), nom_complet = ?, role = ? WHERE id = ?";
            try (Connection c = DBConnection.getConnection();
                 PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, u.getUsername().trim());
                ps.setString(2, newPlainPasswordOrNull);
                ps.setString(3, u.getNomComplet().trim());
                ps.setString(4, u.getRole().name());
                ps.setInt(5, u.getId());
                ps.executeUpdate();
            }
        } else {
            String sql = "UPDATE utilisateur SET username = ?, nom_complet = ?, role = ? WHERE id = ?";
            try (Connection c = DBConnection.getConnection();
                 PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, u.getUsername().trim());
                ps.setString(2, u.getNomComplet().trim());
                ps.setString(3, u.getRole().name());
                ps.setInt(4, u.getId());
                ps.executeUpdate();
            }
        }
    }

    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM utilisateur WHERE id = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}

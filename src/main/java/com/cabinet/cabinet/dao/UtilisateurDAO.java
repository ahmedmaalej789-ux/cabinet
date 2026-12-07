package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UtilisateurDAO {
    private static final String USER_SELECT =
            "SELECT u.id,u.username,u.nom_complet,u.role,u.matricule_medecin,"
                    + "CONCAT(d.nom,' ',d.prenom) AS nom_medecin,"
                    + "d.specialite AS specialite_medecin "
                    + "FROM utilisateur u LEFT JOIN medecin d "
                    + "ON d.matricule=u.matricule_medecin";

    public UtilisateurDAO() {
        this(true);
    }

    public UtilisateurDAO(boolean initializeSchema) {
        if (initializeSchema) initSchema();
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
        String sql = USER_SELECT
                + " WHERE u.username = ? AND u.password_hash = SHA2(?, 256)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("id");
                    String u = rs.getString("username");
                    String nom = rs.getString("nom_complet");
                    return Optional.of(map(rs, id, u, nom,
                            Role.fromString(rs.getString("role"))));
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
        try (Connection c = DBConnection.getConnection()) {
            return findAll(c);
        }
    }

    public List<Utilisateur> findAll(Connection c) throws SQLException {
        List<Utilisateur> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(USER_SELECT + " ORDER BY u.username");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs, rs.getInt("id"), rs.getString("username"),
                        rs.getString("nom_complet"), Role.fromString(rs.getString("role"))));
            }
        }
        return list;
    }

    public List<Medecin> findEligibleDoctors(int exceptUserId) throws SQLException {
        String sql = "SELECT m.matricule,m.nom,m.prenom,m.specialite,m.telephone "
                + "FROM medecin m WHERE NOT EXISTS (SELECT 1 FROM utilisateur u "
                + "WHERE u.matricule_medecin=m.matricule AND u.id<>?) "
                + "ORDER BY m.nom,m.prenom";
        List<Medecin> doctors = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, exceptUserId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    doctors.add(new Medecin(result.getString("matricule"),
                            result.getString("nom"), result.getString("prenom"),
                            result.getString("specialite"), result.getString("telephone")));
                }
            }
        }
        return doctors;
    }

    public boolean usernameExists(Connection c, String username, int exceptUserId)
            throws SQLException {
        String sql = "SELECT 1 FROM utilisateur "
                + "WHERE LOWER(username)=LOWER(?) AND id<>? LIMIT 1";
        try (PreparedStatement statement = c.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setInt(2, exceptUserId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public Utilisateur findById(Connection c, int userId) throws SQLException {
        try (PreparedStatement statement = c.prepareStatement(USER_SELECT + " WHERE u.id=?")) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return map(result, result.getInt("id"), result.getString("username"),
                        result.getString("nom_complet"),
                        Role.fromString(result.getString("role")));
            }
        }
    }

    public long countAdmins(Connection c) throws SQLException {
        try (PreparedStatement statement = c.prepareStatement(
                "SELECT COUNT(*) FROM utilisateur WHERE role='ADMIN'");
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getLong(1) : 0;
        }
    }

    public boolean lockDoctor(Connection c, String doctorId) throws SQLException {
        try (PreparedStatement statement = c.prepareStatement(
                "SELECT matricule FROM medecin WHERE matricule=? FOR UPDATE")) {
            statement.setString(1, doctorId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public boolean doctorAssignedToAnotherUser(Connection c, String doctorId, int exceptUserId)
            throws SQLException {
        try (PreparedStatement statement = c.prepareStatement(
                "SELECT id FROM utilisateur WHERE matricule_medecin=? AND id<>? "
                        + "LIMIT 1 FOR UPDATE")) {
            statement.setString(1, doctorId);
            statement.setInt(2, exceptUserId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private Utilisateur map(ResultSet rs, int id, String username, String fullName, Role role)
            throws SQLException {
        return new Utilisateur(id, username, fullName, role,
                rs.getString("matricule_medecin"), rs.getString("nom_medecin"),
                rs.getString("specialite_medecin"));
    }

    public void insert(Utilisateur u, String plainPassword) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            insert(c, u, plainPassword);
        }
    }

    public void insert(Connection c, Utilisateur u, String plainPassword) throws SQLException {
        String sql = "INSERT INTO utilisateur "
                + "(username, password_hash, nom_complet, role, matricule_medecin) "
                + "VALUES (?, SHA2(?, 256), ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getUsername().trim());
            ps.setString(2, plainPassword);
            ps.setString(3, u.getNomComplet() != null ? u.getNomComplet().trim() : u.getUsername());
            ps.setString(4, u.getRole() != null ? u.getRole().name() : Role.SECRETARY.name());
            ps.setString(5, u.getMatriculeMedecin());
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    u.setId(gk.getInt(1));
                }
            }
        }
    }

    public void update(Utilisateur u, String newPlainPasswordOrNull) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            update(c, u, newPlainPasswordOrNull);
        }
    }

    public void update(Connection c, Utilisateur u, String newPlainPasswordOrNull)
            throws SQLException {
        if (newPlainPasswordOrNull != null && !newPlainPasswordOrNull.isBlank()) {
            String sql = "UPDATE utilisateur SET username = ?, password_hash = SHA2(?, 256), "
                    + "nom_complet = ?, role = ?, matricule_medecin = ? WHERE id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, u.getUsername().trim());
                ps.setString(2, newPlainPasswordOrNull);
                ps.setString(3, u.getNomComplet().trim());
                ps.setString(4, u.getRole().name());
                ps.setString(5, u.getMatriculeMedecin());
                ps.setInt(6, u.getId());
                ps.executeUpdate();
            }
        } else {
            String sql = "UPDATE utilisateur SET username = ?, nom_complet = ?, role = ?, "
                    + "matricule_medecin = ? WHERE id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, u.getUsername().trim());
                ps.setString(2, u.getNomComplet().trim());
                ps.setString(3, u.getRole().name());
                ps.setString(4, u.getMatriculeMedecin());
                ps.setInt(5, u.getId());
                ps.executeUpdate();
            }
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            delete(c, id);
        }
    }

    public void delete(Connection c, int id) throws SQLException {
        String sql = "DELETE FROM utilisateur WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}

package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.UtilisateurDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * User account management. Every operation requires an ADMIN session,
 * so secretaries are blocked here even if the UI were bypassed.
 */
public class UtilisateurService {
    private final UtilisateurDAO dao;
    private final AuditService auditService;

    public UtilisateurService() {
        this(new UtilisateurDAO(false), new AuditService());
    }

    UtilisateurService(UtilisateurDAO dao, AuditService auditService) {
        this.dao = dao;
        this.auditService = auditService;
    }

    public List<Utilisateur> listUsers() throws SQLException {
        UserSession.getInstance().requireAdmin();
        return dao.findAll();
    }

    public List<com.cabinet.cabinet.model.Medecin> listEligibleDoctors(int exceptUserId)
            throws SQLException {
        UserSession.getInstance().requireAdmin();
        return dao.findEligibleDoctors(exceptUserId);
    }

    public void createUser(String username, String fullName, String password, Role role)
            throws SQLException {
        createUser(username, fullName, password, password, role, null);
    }

    public void createUser(
            String username, String fullName, String password, Role role, String doctorId)
            throws SQLException {
        createUser(username, fullName, password, password, role, doctorId);
    }

    public void createUser(
            String username, String fullName, String password, String confirmation,
            Role role, String doctorId) throws SQLException {
        UserSession.getInstance().requireAdmin();
        String normalizedUsername = validateUsername(username);
        String normalizedName = validateFullName(fullName);
        Role effectiveRole = role == null ? Role.SECRETARY : role;
        validatePassword(password);
        validatePasswordConfirmation(password, confirmation);
        String assignedDoctorId = requireDoctorSelection(effectiveRole, doctorId);

        Utilisateur created = new Utilisateur(normalizedUsername, normalizedName,
                effectiveRole, assignedDoctorId);
        runAuditedTransaction(connection -> {
            ensureUsernameAvailable(dao.usernameExists(connection, normalizedUsername, 0));
            validateDoctorAssignment(connection, effectiveRole, assignedDoctorId, 0);
            dao.insert(connection, created, password);
            auditService.record(connection, "CREATE", "USER",
                    Integer.toString(created.getId()), "Compte créé, rôle : " + effectiveRole);
        });
    }

    public void updateUser(Utilisateur updated, String newPassword) throws SQLException {
        updateUser(updated, newPassword, newPassword);
    }

    public void updateUser(
            Utilisateur updated, String newPassword, String confirmation) throws SQLException {
        UserSession.getInstance().requireAdmin();
        String normalizedUsername = validateUsername(updated.getUsername());
        String normalizedName = validateFullName(updated.getNomComplet());
        Role role = updated.getRole() == null ? Role.SECRETARY : updated.getRole();
        boolean changePassword = newPassword != null && !newPassword.isEmpty();
        if (changePassword) {
            validatePassword(newPassword);
            validatePasswordConfirmation(newPassword, confirmation);
        }

        runAuditedTransaction(connection -> {
            Utilisateur existing = dao.findById(connection, updated.getId());
            if (existing == null) {
                throw new IllegalArgumentException("Utilisateur introuvable.");
            }
            ensureUsernameAvailable(
                    dao.usernameExists(connection, normalizedUsername, updated.getId()));
            validateOwnRoleChange(existing, role);
            if (existing.isAdmin() && role != Role.ADMIN && dao.countAdmins(connection) <= 1) {
                throw new IllegalStateException("Au moins un administrateur doit rester.");
            }

            String assignedDoctorId = resolveDoctorSelection(role,
                    updated.getMatriculeMedecin(), existing.getRole(),
                    existing.getMatriculeMedecin());
            validateDoctorAssignment(connection, role, assignedDoctorId, updated.getId());

            Utilisateur safeUpdate = new Utilisateur(updated.getId(), normalizedUsername,
                    normalizedName, role, assignedDoctorId);
            dao.update(connection, safeUpdate, changePassword ? newPassword : null);
            auditService.record(connection, "UPDATE", "USER",
                    Integer.toString(safeUpdate.getId()),
                    "Compte modifié, rôle : " + safeUpdate.getRole()
                            + (changePassword ? ", mot de passe modifié" : ""));
        });
    }

    public void deleteUser(Utilisateur target) throws SQLException {
        UserSession.getInstance().requireAdmin();
        Utilisateur me = UserSession.getInstance().getCurrentUser();
        if (me != null && me.getId() == target.getId()) {
            throw new IllegalStateException("Vous ne pouvez pas supprimer votre propre compte.");
        }
        runAuditedTransaction(connection -> {
            Utilisateur existing = dao.findById(connection, target.getId());
            if (existing == null) {
                throw new IllegalArgumentException("Utilisateur introuvable.");
            }
            if (existing.isAdmin() && dao.countAdmins(connection) <= 1) {
                throw new IllegalStateException("Impossible de supprimer le dernier administrateur.");
            }
            dao.delete(connection, existing.getId());
            auditService.record(connection, "DELETE", "USER",
                    Integer.toString(existing.getId()), "Compte supprimé");
        });
    }

    private void validateDoctorAssignment(
            Connection connection, Role role, String doctorId, int exceptUserId)
            throws SQLException {
        if (role != Role.DOCTOR) return;
        if (!dao.lockDoctor(connection, doctorId)) {
            throw new IllegalArgumentException("Le médecin sélectionné n'existe plus.");
        }
        ensureDoctorNotAssigned(dao.doctorAssignedToAnotherUser(
                connection, doctorId, exceptUserId));
    }

    private void runAuditedTransaction(SqlOperation operation) throws SQLException {
        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                operation.run(connection);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    @FunctionalInterface
    private interface SqlOperation {
        void run(Connection connection) throws SQLException;
    }

    static String validateUsername(String username) {
        String value = username == null ? "" : username.trim();
        if (value.length() < 3 || value.length() > 50) {
            throw new IllegalArgumentException(
                    "Le nom d'utilisateur doit contenir 3 à 50 caractères.");
        }
        if (!value.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException(
                    "Nom d'utilisateur : lettres, chiffres, point, tiret uniquement.");
        }
        return value;
    }

    static String validateFullName(String fullName) {
        String value = fullName == null ? "" : fullName.trim();
        if (value.isEmpty() || value.length() > 100) {
            throw new IllegalArgumentException(
                    "Le nom complet est obligatoire (100 caractères maximum).");
        }
        return value;
    }

    static void validatePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException(
                    "Le mot de passe doit contenir au moins 6 caractères.");
        }
    }

    static void validatePasswordConfirmation(String password, String confirmation) {
        if (!password.equals(confirmation)) {
            throw new IllegalArgumentException("Les mots de passe ne correspondent pas.");
        }
    }

    static String requireDoctorSelection(Role role, String doctorId) {
        if (role != Role.DOCTOR) return null;
        if (doctorId == null || doctorId.isBlank()) {
            throw new IllegalArgumentException(
                    "Sélectionnez un médecin pour créer un compte médecin.");
        }
        return doctorId;
    }

    static String resolveDoctorSelection(
            Role role, String requestedDoctorId, Role existingRole, String existingDoctorId) {
        if (role == Role.DOCTOR && (requestedDoctorId == null || requestedDoctorId.isBlank())
                && existingRole == Role.DOCTOR) {
            requestedDoctorId = existingDoctorId;
        }
        return requireDoctorSelection(role, requestedDoctorId);
    }

    static void ensureUsernameAvailable(boolean exists) {
        if (exists) {
            throw new IllegalArgumentException("Ce nom d'utilisateur existe déjà.");
        }
    }

    static void ensureDoctorNotAssigned(boolean assigned) {
        if (assigned) {
            throw new IllegalArgumentException(
                    "Ce médecin est déjà associé à un autre compte utilisateur.");
        }
    }

    private void validateOwnRoleChange(Utilisateur existing, Role newRole) {
        Utilisateur me = UserSession.getInstance().getCurrentUser();
        if (me != null && me.getId() == existing.getId() && existing.getRole() != newRole) {
            throw new IllegalStateException("Vous ne pouvez pas modifier votre propre rôle.");
        }
    }

}

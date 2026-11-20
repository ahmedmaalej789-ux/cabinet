package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.UtilisateurDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.SQLException;
import java.util.List;

/**
 * User account management. Every operation requires an ADMIN session,
 * so secretaries are blocked here even if the UI were bypassed.
 */
public class UtilisateurService {

    private final UtilisateurDAO dao = new UtilisateurDAO();

    public List<Utilisateur> listUsers() throws SQLException {
        UserSession.getInstance().requireAdmin();
        return dao.findAll();
    }

    public void createUser(String username, String nomComplet, String password, Role role) throws SQLException {
        UserSession.getInstance().requireAdmin();
        String name = validateUsername(username);
        validatePassword(password);

        if (usernameTaken(dao.findAll(), name, 0)) {
            throw new IllegalArgumentException("Ce nom d'utilisateur existe déjà.");
        }
        String full = nomComplet == null ? "" : nomComplet.trim();
        dao.insert(new Utilisateur(name, full, role == null ? Role.SECRETARY : role), password);
    }

    public void updateUser(Utilisateur updated, String newPassword) throws SQLException {
        UserSession.getInstance().requireAdmin();
        String name = validateUsername(updated.getUsername());
        boolean changePassword = newPassword != null && !newPassword.isEmpty();
        if (changePassword) validatePassword(newPassword);

        List<Utilisateur> users = dao.findAll();
        Utilisateur existing = users.stream()
                .filter(u -> u.getId() == updated.getId())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable."));

        if (usernameTaken(users, name, updated.getId())) {
            throw new IllegalArgumentException("Ce nom d'utilisateur existe déjà.");
        }

        Utilisateur me = UserSession.getInstance().getCurrentUser();
        if (me != null && me.getId() == existing.getId() && existing.getRole() != updated.getRole()) {
            throw new IllegalStateException("Vous ne pouvez pas modifier votre propre rôle.");
        }
        if (existing.isAdmin() && !updated.isAdmin() && countAdmins(users) <= 1) {
            throw new IllegalStateException("Au moins un administrateur doit rester.");
        }

        dao.update(new Utilisateur(updated.getId(), name, updated.getNomComplet(), updated.getRole()),
                changePassword ? newPassword : null);
    }

    public void deleteUser(Utilisateur target) throws SQLException {
        UserSession.getInstance().requireAdmin();

        Utilisateur me = UserSession.getInstance().getCurrentUser();
        if (me != null && me.getId() == target.getId()) {
            throw new IllegalStateException("Vous ne pouvez pas supprimer votre propre compte.");
        }
        if (target.isAdmin() && countAdmins(dao.findAll()) <= 1) {
            throw new IllegalStateException("Impossible de supprimer le dernier administrateur.");
        }
        dao.delete(target.getId());
    }

    private String validateUsername(String username) {
        String u = username == null ? "" : username.trim();
        if (u.length() < 3 || u.length() > 50) {
            throw new IllegalArgumentException("Le nom d'utilisateur doit contenir 3 à 50 caractères.");
        }
        if (!u.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Nom d'utilisateur : lettres, chiffres, point, tiret uniquement.");
        }
        return u;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 6 caractères.");
        }
    }

    private boolean usernameTaken(List<Utilisateur> users, String name, int exceptId) {
        return users.stream().anyMatch(u -> u.getId() != exceptId && u.getUsername().equalsIgnoreCase(name));
    }

    private long countAdmins(List<Utilisateur> users) {
        return users.stream().filter(Utilisateur::isAdmin).count();
    }
}
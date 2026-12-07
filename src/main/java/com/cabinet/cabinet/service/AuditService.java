package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AuditDAO;
import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.model.AuditEntry;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AuditService {
    public static final int PAGE_SIZE = 50;
    private static final Set<String> SENSITIVE_LABELS = Set.of(
            "password", "password_hash", "token", "authorization", "diagnosis",
            "clinical_notes", "medical_history", "allergies", "prescription");

    private final AuditDAO dao;

    public AuditService() {
        this(new AuditDAO());
    }

    public AuditService(AuditDAO dao) {
        this.dao = dao;
    }

    public void record(
            String action, String entityType, String entityId, String details)
            throws SQLException {
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        if (user == null) throw new SecurityException("Utilisateur non connecté.");
        dao.insert(user.getId(), user.getUsername(), normalize(action, 60),
                normalize(entityType, 60), normalizeNullable(entityId, 100),
                sanitizeDetails(details));
    }

    public void record(
            Connection connection, String action, String entityType,
            String entityId, String details) throws SQLException {
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        if (user == null) throw new SecurityException("Utilisateur non connecté.");
        dao.insert(connection, user.getId(), user.getUsername(),
                normalize(action, 60), normalize(entityType, 60),
                normalizeNullable(entityId, 100), sanitizeDetails(details));
    }

    public void recordLoginFailure(String username) throws SQLException {
        dao.insert(null, normalize(username, 50), "LOGIN_FAILED", "SESSION",
                null, "Échec d'authentification");
    }

    public void recordLoginSuccess(Utilisateur user) throws SQLException {
        if (user == null) throw new IllegalArgumentException("Utilisateur requis.");
        dao.insert(user.getId(), normalize(user.getUsername(), 50), "LOGIN",
                "SESSION", Integer.toString(user.getId()), "Connexion réussie");
    }

    public List<AuditEntry> search(
            String username, String action, String entity,
            LocalDate from, LocalDate to, int page) throws SQLException {
        UserSession.getInstance().requireAdmin();
        validateDateRange(from, to);
        int safePage = Math.max(0, page);
        long offset = (long) safePage * PAGE_SIZE;
        if (offset > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("La page demandée est trop éloignée.");
        }
        return dao.find(normalizeNullable(username, 50), normalizeNullable(action, 60),
                normalizeNullable(entity, 60), from, to, PAGE_SIZE, (int) offset);
    }

    public long count(
            String username, String action, String entity,
            LocalDate from, LocalDate to) throws SQLException {
        UserSession.getInstance().requireAdmin();
        validateDateRange(from, to);
        return dao.count(normalizeNullable(username, 50), normalizeNullable(action, 60),
                normalizeNullable(entity, 60), from, to);
    }

    private String sanitizeDetails(String details) {
        if (details == null || details.isBlank()) return null;
        String safe = details;
        String lower = safe.toLowerCase(Locale.ROOT);
        for (String sensitive : SENSITIVE_LABELS) {
            if (lower.contains(sensitive)) {
                throw new IllegalArgumentException(
                        "Les détails d'audit ne peuvent pas contenir de données sensibles.");
            }
        }
        return safe.length() > 4000 ? safe.substring(0, 4000) : safe;
    }

    private String normalize(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Une valeur d'audit requise est manquante.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException("Une valeur d'audit dépasse sa taille autorisée.");
        }
        return trimmed;
    }

    private String normalizeNullable(String value, int maxLength) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException("Un filtre dépasse sa taille autorisée.");
        }
        return trimmed;
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "La date de début ne peut pas dépasser la date de fin.");
        }
    }
}

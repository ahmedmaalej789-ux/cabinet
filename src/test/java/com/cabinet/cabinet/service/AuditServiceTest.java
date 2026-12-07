package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AuditDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class AuditServiceTest {
    private static final class RecordingAuditDAO extends AuditDAO {
        private boolean inserted;
        private String savedDetails;

        @Override
        public void insert(Integer userId, String username, String action, String entityType,
                           String entityId, String details) {
            inserted = true;
            savedDetails = details;
        }

        @Override
        public void insert(Connection connection, Integer userId, String username,
                           String action, String entityType, String entityId, String details)
                throws SQLException {
            inserted = true;
            savedDetails = details;
        }
    }

    @AfterEach
    void clearSession() {
        UserSession.getInstance().logout();
    }

    @Test
    void rejectsSensitiveDetailsBeforePersisting() {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        RecordingAuditDAO dao = new RecordingAuditDAO();

        assertThrows(IllegalArgumentException.class, () ->
                new AuditService(dao).record(
                        "UPDATE", "MEDICAL_RECORD", "5551234", "diagnosis: private"));
        assertFalse(dao.inserted);
    }

    @Test
    void persistsSafeDetailsWithAuthenticatedIdentity() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        RecordingAuditDAO dao = new RecordingAuditDAO();

        new AuditService(dao).record(" UPDATE ", " PATIENT ", " patient-1 ",
                "Administrative profile updated");

        assertTrue(dao.inserted);
        assertEquals("Administrative profile updated", dao.savedDetails);
    }
}

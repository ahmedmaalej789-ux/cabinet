package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AuditDAO;
import com.cabinet.cabinet.dao.UtilisateurDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UtilisateurServiceValidationTest {
    private final UserSession session = UserSession.getInstance();
    private final UtilisateurService service = new UtilisateurService(
            new UtilisateurDAO(false), new AuditService(new AuditDAO()));

    @AfterEach
    void clearSession() {
        session.logout();
    }

    @Test
    void roleWithoutDoctorAssociationNeedsNoDoctor() {
        assertNull(UtilisateurService.requireDoctorSelection(Role.ADMIN, null));
        assertNull(UtilisateurService.requireDoctorSelection(Role.SECRETARY, "ignored"));
    }

    @Test
    void doctorRoleRequiresAnAssociation() {
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.requireDoctorSelection(Role.DOCTOR, null));
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.requireDoctorSelection(Role.DOCTOR, " "));
        assertEquals("DOC-42",
                UtilisateurService.requireDoctorSelection(Role.DOCTOR, "DOC-42"));
    }

    @Test
    void existingDoctorAssociationIsPreservedUnlessChangedExplicitly() {
        assertEquals("DOC-42", UtilisateurService.resolveDoctorSelection(
                Role.DOCTOR, null, Role.DOCTOR, "DOC-42"));
        assertEquals("DOC-43", UtilisateurService.resolveDoctorSelection(
                Role.DOCTOR, "DOC-43", Role.DOCTOR, "DOC-42"));
        assertNull(UtilisateurService.resolveDoctorSelection(
                Role.SECRETARY, null, Role.DOCTOR, "DOC-42"));
    }

    @Test
    void assignedDoctorsAndDuplicateUsernamesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.ensureDoctorNotAssigned(true));
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.ensureUsernameAvailable(true));
        UtilisateurService.ensureDoctorNotAssigned(false);
        UtilisateurService.ensureUsernameAvailable(false);
    }

    @Test
    void usernameAndFullNameAreValidated() {
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.validateUsername("  "));
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.validateFullName("  "));
        assertEquals("Amel Trabelsi", UtilisateurService.validateFullName(" Amel Trabelsi "));
    }

    @Test
    void passwordMinimumAndConfirmationAreValidated() {
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.validatePassword("12345"));
        assertThrows(IllegalArgumentException.class,
                () -> UtilisateurService.validatePasswordConfirmation("secret1", "secret2"));
        UtilisateurService.validatePassword("secret1");
        UtilisateurService.validatePasswordConfirmation("secret1", "secret1");
    }

    @Test
    void serviceRejectsNonAdminAndPreventsSelfDeletion() {
        Utilisateur secretary = new Utilisateur(7, "secretary", "Secrétaire", Role.SECRETARY);
        session.login(secretary);
        assertThrows(SecurityException.class,
                () -> service.createUser("newuser", "Nouveau", "secret1", Role.ADMIN));

        Utilisateur admin = new Utilisateur(8, "admin", "Administrateur", Role.ADMIN);
        session.login(admin);
        assertThrows(IllegalStateException.class, () -> service.deleteUser(admin));
    }
}

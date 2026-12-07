package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AuditDAO;
import com.cabinet.cabinet.dao.DoctorAnalyticsDAO;
import com.cabinet.cabinet.dao.MedicalRecordDAO;
import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.dao.PrescriptionDAO;
import com.cabinet.cabinet.model.MedicalProfile;
import com.cabinet.cabinet.model.PrescriptionItem;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ClinicalAccessControlTest {
    @AfterEach
    void clearSession() {
        UserSession.getInstance().logout();
    }

    @Test
    void secretaryCannotReadClinicalProfiles() {
        UserSession.getInstance().login(
                new Utilisateur(1, "secretary", "Secretary", Role.SECRETARY));
        MedicalRecordService service = new MedicalRecordService(
                new MedicalRecordDAO(), new PatientDAO(), new AuditService(new AuditDAO()));

        assertThrows(SecurityException.class, () -> service.getProfile("5551234"));
    }

    @Test
    void secretaryCannotIssuePrescription() {
        UserSession.getInstance().login(
                new Utilisateur(1, "secretary", "Secretary", Role.SECRETARY));
        PrescriptionService service = new PrescriptionService(null, null, null);

        assertThrows(SecurityException.class, () -> service.issue(1, java.util.List.of(), null));
    }

    @Test
    void secretaryCannotLoadDoctorAnalytics() {
        UserSession.getInstance().login(
                new Utilisateur(1, "secretary", "Secretary", Role.SECRETARY));
        DoctorAnalyticsService service = new DoctorAnalyticsService(new DoctorAnalyticsDAO());

        assertThrows(SecurityException.class, () -> service.load(
                LocalDate.now().minusDays(7), LocalDate.now(), null, null));
    }

    @Test
    void secretaryCannotSearchAuditHistory() {
        UserSession.getInstance().login(
                new Utilisateur(1, "secretary", "Secretary", Role.SECRETARY));
        AuditService service = new AuditService(new AuditDAO());

        assertThrows(SecurityException.class, () -> service.search(
                null, null, null, null, null, 0));
    }

    @Test
    void doctorMustHaveAssociatedAccountBeforeAccessingClinicalRecords() {
        UserSession.getInstance().login(
                new Utilisateur(2, "doctor", "Doctor", Role.DOCTOR));
        MedicalRecordService service = new MedicalRecordService(
                new MedicalRecordDAO(), new PatientDAO(), new AuditService(new AuditDAO()));

        assertThrows(SecurityException.class, service::findAccessiblePatients);
    }

    @Test
    void rejectsInvalidBloodGroupBeforeDatabaseWrite() {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        MedicalRecordService service = new MedicalRecordService(
                new MedicalRecordDAO(), new PatientDAO(), new AuditService(new AuditDAO()));

        assertThrows(IllegalArgumentException.class, () -> service.saveProfile(
                new MedicalProfile("5551234", "X+", null, null, null, null)));
    }

    @Test
    void rejectsEmptyPrescriptionBeforeDatabaseWrite() {
        UserSession.getInstance().login(new Utilisateur(
                2, "doctor", "Doctor", Role.DOCTOR, "D1"));
        PrescriptionService service = new PrescriptionService(null, null, null);

        assertThrows(IllegalArgumentException.class, () ->
                service.issue(1, java.util.List.<PrescriptionItem>of(), null));
    }

    @Test
    void administratorCannotIssuePrescriptionAsPrescribingDoctor() {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        PrescriptionService service = new PrescriptionService(null, null, null);

        assertThrows(SecurityException.class, () ->
                service.issue(1, java.util.List.of(), null));
    }

    @Test
    void doctorCannotUseAdministrativePatientDirectory() {
        UserSession.getInstance().login(new Utilisateur(
                2, "doctor", "Doctor", Role.DOCTOR, "D1"));
        PatientManagementService service =
                new PatientManagementService(null, null);

        assertThrows(SecurityException.class, service::findAll);
    }

    @Test
    void secretaryCannotLoadDoctorFilterDataForAnalytics() {
        UserSession.getInstance().login(
                new Utilisateur(1, "secretary", "Secretary", Role.SECRETARY));
        DoctorAnalyticsService service =
                new DoctorAnalyticsService(new DoctorAnalyticsDAO(), null);

        assertThrows(SecurityException.class, service::listDoctors);
    }

    @Test
    void doctorWithoutAssociationCannotLoadDoctorFilterData() {
        UserSession.getInstance().login(
                new Utilisateur(2, "doctor", "Doctor", Role.DOCTOR));
        MedicalRecordService service = new MedicalRecordService(null, null, null, null);

        assertThrows(SecurityException.class, service::findAccessibleDoctors);
    }

    @Test
    void rejectsReversedMedicalTimelineDateRange() {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));
        MedicalRecordService service = new MedicalRecordService(null, null, null, null);

        assertThrows(IllegalArgumentException.class, () -> service.findConsultations(
                "5551234", LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)));
    }
}

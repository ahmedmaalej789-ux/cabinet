package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.MedicalRecordDAO;
import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.model.MedicalProfile;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class MedicalRecordService {
    private final MedicalRecordDAO dao;
    private final PatientDAO patientDAO;
    private final MedecinDAO medecinDAO;
    private final AuditService auditService;

    public MedicalRecordService() {
        this(new MedicalRecordDAO(), new PatientDAO(), new MedecinDAO(),
                new AuditService());
    }

    public MedicalRecordService(
            MedicalRecordDAO dao, PatientDAO patientDAO, AuditService auditService) {
        this(dao, patientDAO, new MedecinDAO(), auditService);
    }

    public MedicalRecordService(
            MedicalRecordDAO dao, PatientDAO patientDAO, MedecinDAO medecinDAO,
            AuditService auditService) {
        this.dao = dao;
        this.patientDAO = patientDAO;
        this.medecinDAO = medecinDAO;
        this.auditService = auditService;
    }

    public List<Patient> findAccessiblePatients() throws SQLException {
        UserSession session = UserSession.getInstance();
        session.requireClinicalAccess();
        Utilisateur user = session.getCurrentUser();
        if (user.isDoctor()) {
            if (user.getMatriculeMedecin() == null) {
                throw new SecurityException("Ce compte médecin n'est pas associé à un médecin.");
            }
            return dao.findPatientsForDoctor(user.getMatriculeMedecin());
        }
        return patientDAO.findAll();
    }

    public List<com.cabinet.cabinet.model.Medecin> findAccessibleDoctors()
            throws SQLException {
        UserSession session = UserSession.getInstance();
        session.requireClinicalAccess();
        Utilisateur user = session.getCurrentUser();
        if (user.isDoctor()) {
            if (user.getMatriculeMedecin() == null) {
                throw new SecurityException("Ce compte médecin n'est pas associé à un médecin.");
            }
            return medecinDAO.findByMatricule(user.getMatriculeMedecin()).stream().toList();
        }
        return medecinDAO.findAll();
    }

    public MedicalProfile getProfile(String patientTelephone) throws SQLException {
        requirePatientAccess(patientTelephone);
        return dao.findProfile(patientTelephone);
    }

    public void saveProfile(MedicalProfile profile) throws SQLException {
        requirePatientAccess(profile.telephonePatient());
        validateText(profile.bloodGroup(), 5, "Groupe sanguin");
        validateText(profile.knownAllergies(), 20_000, "Allergies");
        validateText(profile.chronicDiseases(), 20_000, "Maladies chroniques");
        validateText(profile.medicalHistory(), 20_000, "Antécédents");
        validateText(profile.clinicalObservations(), 20_000, "Observations");
        if (profile.bloodGroup() != null && !profile.bloodGroup().isBlank()
                && !profile.bloodGroup().matches("(?i)^(A|B|AB|O)[+-]$")) {
            throw new IllegalArgumentException("Groupe sanguin invalide.");
        }

        Utilisateur user = UserSession.getInstance().getCurrentUser();
        transaction(connection -> {
            dao.saveProfile(connection, profile, user.getId());
            auditService.record(connection, "UPDATE", "MEDICAL_RECORD",
                    profile.telephonePatient(), "Profil clinique modifié");
        });
    }

    public List<Consultation> findConsultations(
            String patientTelephone, LocalDate from, LocalDate to) throws SQLException {
        return findConsultations(patientTelephone, null, from, to);
    }

    public List<Consultation> findConsultations(
            String patientTelephone, String selectedDoctorId,
            LocalDate from, LocalDate to) throws SQLException {
        requirePatientAccess(patientTelephone);
        validateDateRange(from, to);
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        String doctorId = user.isDoctor()
                ? user.getMatriculeMedecin() : normalize(selectedDoctorId);
        if (user.isDoctor() && selectedDoctorId != null
                && !selectedDoctorId.equals(doctorId)) {
            throw new SecurityException("Un médecin ne peut filtrer que ses consultations.");
        }
        return dao.findConsultations(patientTelephone, doctorId, from, to);
    }

    public long createConsultation(
            String patientTelephone,
            Integer appointmentId,
            LocalDateTime consultationDate,
            String diagnosis,
            String clinicalNotes,
            String treatmentRecommendations,
            String followUpInstructions) throws SQLException {
        return createConsultation(patientTelephone, currentDoctorId(), appointmentId,
                consultationDate, diagnosis, clinicalNotes, treatmentRecommendations,
                followUpInstructions);
    }

    public long createConsultation(
            String patientTelephone,
            String selectedDoctorId,
            Integer appointmentId,
            LocalDateTime consultationDate,
            String diagnosis,
            String clinicalNotes,
            String treatmentRecommendations,
            String followUpInstructions) throws SQLException {
        requirePatientAccess(patientTelephone);
        validateConsultation(consultationDate, diagnosis, clinicalNotes,
                treatmentRecommendations, followUpInstructions);
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        String doctorId = user.isDoctor()
                ? user.getMatriculeMedecin() : selectedDoctorId;
        if (doctorId == null || doctorId.isBlank()) {
            throw new SecurityException("Une consultation doit être liée à un médecin.");
        }
        if (user.isDoctor() && !doctorId.equals(selectedDoctorId)) {
            throw new SecurityException(
                    "Un médecin ne peut enregistrer que ses propres consultations.");
        }
        if (medecinDAO.findByMatricule(doctorId).isEmpty()) {
            throw new IllegalArgumentException("Médecin introuvable.");
        }
        Consultation consultation = new Consultation(0, patientTelephone, doctorId,
                appointmentId, consultationDate, diagnosis.trim(), clinicalNotes,
                treatmentRecommendations, followUpInstructions, null, null);
        final long[] createdId = new long[1];
        transaction(connection -> {
            requireRelationship(connection, patientTelephone);
            if (appointmentId != null && !dao.isCompletedAppointment(
                    connection, appointmentId, patientTelephone, doctorId)) {
                throw new IllegalArgumentException(
                        "La consultation doit être liée à un rendez-vous effectué "
                                + "du même patient et médecin.");
            }
            createdId[0] = dao.insertConsultation(connection, consultation, user.getId());
            auditService.record(connection, "CREATE", "CONSULTATION",
                    Long.toString(createdId[0]), "Consultation enregistrée");
        });
        return createdId[0];
    }

    public void updateConsultation(Consultation consultation) throws SQLException {
        requirePatientAccess(consultation.telephonePatient());
        validateConsultation(consultation.consultationDate(), consultation.diagnosis(),
                consultation.clinicalNotes(), consultation.treatmentRecommendations(),
                consultation.followUpInstructions());
        String currentDoctor = currentDoctorId();
        transaction(connection -> {
            Consultation existing = dao.findConsultation(connection, consultation.id());
            if (existing == null
                    || !existing.telephonePatient().equals(consultation.telephonePatient())) {
                throw new IllegalArgumentException("Consultation introuvable.");
            }
            if (currentDoctor != null
                    && !currentDoctor.equals(existing.matriculeMedecin())) {
                throw new SecurityException(
                        "Un médecin ne peut modifier que ses propres consultations.");
            }
            Consultation updated = new Consultation(existing.id(),
                    existing.telephonePatient(), existing.matriculeMedecin(),
                    existing.appointmentId(), consultation.consultationDate(),
                    consultation.diagnosis().trim(), consultation.clinicalNotes(),
                    consultation.treatmentRecommendations(),
                    consultation.followUpInstructions(), existing.doctorName(),
                    existing.specialty());
            dao.updateConsultation(connection, updated);
            auditService.record(connection, "UPDATE", "CONSULTATION",
                    Long.toString(updated.id()), "Consultation modifiée");
        });
    }

    private void requirePatientAccess(String telephone) throws SQLException {
        UserSession session = UserSession.getInstance();
        session.requireClinicalAccess();
        if (telephone == null || telephone.isBlank()) {
            throw new IllegalArgumentException("Patient requis.");
        }
        Utilisateur user = session.getCurrentUser();
        if (user.isDoctor()) {
            try (Connection connection = DBConnection.getConnection()) {
                if (user.getMatriculeMedecin() == null
                        || !dao.doctorHasPatientRelationship(
                                connection, user.getMatriculeMedecin(), telephone)) {
                    throw new SecurityException(
                            "Ce dossier n'est pas accessible à ce médecin.");
                }
            }
        }
    }

    private void requireRelationship(Connection connection, String patientTelephone)
            throws SQLException {
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        if (user.isDoctor() && !dao.doctorHasPatientRelationship(
                connection, user.getMatriculeMedecin(), patientTelephone)) {
            throw new SecurityException(
                    "Le médecin doit avoir un rendez-vous antérieur avec ce patient.");
        }
    }

    private String currentDoctorId() {
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        return user.isDoctor() ? user.getMatriculeMedecin() : null;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void validateConsultation(
            LocalDateTime date, String diagnosis, String notes,
            String recommendations, String followUp) {
        if (date == null || date.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "La date de consultation est invalide ou dans le futur.");
        }
        if (diagnosis == null || diagnosis.isBlank()) {
            throw new IllegalArgumentException("Le diagnostic est requis.");
        }
        validateText(diagnosis, 20_000, "Diagnostic");
        validateText(notes, 20_000, "Notes cliniques");
        validateText(recommendations, 20_000, "Recommandations");
        validateText(followUp, 20_000, "Suivi");
    }

    private void validateText(String value, int maxLength, String label) {
        if (value != null && value.length() > maxLength) {
            throw new IllegalArgumentException(label + " dépasse la longueur autorisée.");
        }
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "La date de début ne peut pas dépasser la date de fin.");
        }
    }

    private void transaction(SqlWork operation) throws SQLException {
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
    private interface SqlWork {
        void run(Connection connection) throws SQLException;
    }
}

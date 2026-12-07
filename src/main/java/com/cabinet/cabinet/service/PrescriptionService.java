package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.PrescriptionDAO;
import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.model.Prescription;
import com.cabinet.cabinet.model.PrescriptionItem;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

public class PrescriptionService {
    private final PrescriptionDAO dao;
    private final MedicalRecordService medicalRecordService;
    private final AuditService auditService;

    public PrescriptionService() {
        this(new PrescriptionDAO(), new MedicalRecordService(), new AuditService());
    }

    public PrescriptionService(
            PrescriptionDAO dao, MedicalRecordService medicalRecordService,
            AuditService auditService) {
        this.dao = dao;
        this.medicalRecordService = medicalRecordService;
        this.auditService = auditService;
    }

    public List<Prescription> findByPatient(String telephone) throws SQLException {
        medicalRecordService.getProfile(telephone);
        String doctorId = currentDoctorId();
        return dao.findByPatient(telephone, doctorId);
    }

    public long issue(
            long consultationId, List<PrescriptionItem> items, String instructions)
            throws SQLException {
        requireIssuingDoctor();
        List<PrescriptionItem> safeItems = validateItems(items);
        validateOptionalText(instructions, 20_000, "Instructions générales");
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        final long[] resultId = new long[1];
        transaction(connection -> {
            Consultation consultation = dao.findConsultation(connection, consultationId);
            requireOwnConsultation(consultation, user);
            resultId[0] = dao.insert(connection, newReference(), consultation,
                    user.getId(), null, instructions, safeItems);
            auditService.record(connection, "CREATE", "PRESCRIPTION",
                    Long.toString(resultId[0]), "Ordonnance émise");
        });
        return resultId[0];
    }

    public long amend(
            long prescriptionId, List<PrescriptionItem> items, String instructions)
            throws SQLException {
        requireIssuingDoctor();
        List<PrescriptionItem> safeItems = validateItems(items);
        validateOptionalText(instructions, 20_000, "Instructions générales");
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        final long[] resultId = new long[1];
        transaction(connection -> {
            Prescription original = dao.findById(connection, prescriptionId);
            if (original == null) throw new IllegalArgumentException("Ordonnance introuvable.");
            if (!"ISSUED".equals(original.status())) {
                throw new IllegalStateException(
                        "Seule une ordonnance en cours peut être amendée.");
            }
            if (!user.getMatriculeMedecin().equals(original.doctorId())) {
                throw new SecurityException(
                        "Vous ne pouvez amender que vos propres ordonnances.");
            }
            Consultation consultation = dao.findConsultation(
                    connection, original.consultationId());
            if (consultation == null) {
                throw new IllegalStateException("Consultation associée introuvable.");
            }
            resultId[0] = dao.insert(connection, newReference(), consultation,
                    user.getId(), original.id(), instructions, safeItems);
            dao.setStatus(connection, original.id(), "ISSUED", "AMENDED");
            auditService.record(connection, "AMEND", "PRESCRIPTION",
                    Long.toString(resultId[0]), "Nouvelle version émise");
        });
        return resultId[0];
    }

    public void cancel(long prescriptionId) throws SQLException {
        requireIssuingDoctor();
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        transaction(connection -> {
            Prescription prescription = dao.findById(connection, prescriptionId);
            if (prescription == null) {
                throw new IllegalArgumentException("Ordonnance introuvable.");
            }
            if (!user.getMatriculeMedecin().equals(prescription.doctorId())) {
                throw new SecurityException(
                        "Vous ne pouvez annuler que vos propres ordonnances.");
            }
            dao.setStatus(connection, prescription.id(), "ISSUED", "CANCELLED");
            auditService.record(connection, "CANCEL", "PRESCRIPTION",
                    Long.toString(prescription.id()), "Ordonnance annulée");
        });
    }

    public void recordExport(Prescription prescription) throws SQLException {
        medicalRecordService.getProfile(prescription.patientTelephone());
        UserSession.getInstance().requireClinicalAccess();
        auditService.record("EXPORT", "PRESCRIPTION",
                Long.toString(prescription.id()), "Document imprimable généré");
    }

    private void requireOwnConsultation(Consultation consultation, Utilisateur user) {
        if (consultation == null) {
            throw new IllegalArgumentException("Consultation introuvable.");
        }
        if (!user.getMatriculeMedecin().equals(consultation.matriculeMedecin())) {
            throw new SecurityException(
                    "Une ordonnance ne peut être émise que par le médecin de la consultation.");
        }
    }

    private void requireIssuingDoctor() {
        UserSession session = UserSession.getInstance();
        if (!session.isDoctor()) {
            throw new SecurityException(
                    "Seul le médecin prescripteur peut émettre ou modifier une ordonnance.");
        }
        Utilisateur user = session.getCurrentUser();
        if (user.getMatriculeMedecin() == null || user.getMatriculeMedecin().isBlank()) {
            throw new SecurityException("Compte médecin non associé à un médecin.");
        }
    }

    private String currentDoctorId() {
        UserSession session = UserSession.getInstance();
        if (session.isDoctor()) return session.getCurrentUser().getMatriculeMedecin();
        if (session.isAdmin()) return null;
        throw new SecurityException("Accès aux ordonnances non autorisé.");
    }

    private List<PrescriptionItem> validateItems(List<PrescriptionItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException(
                    "Ajoutez au moins un médicament à l'ordonnance.");
        }
        if (items.size() > 50) {
            throw new IllegalArgumentException("Maximum 50 lignes par ordonnance.");
        }
        for (PrescriptionItem item : items) {
            if (item == null) throw new IllegalArgumentException("Ligne de médicament invalide.");
            validateRequired(item.medicationName(), 200, "Médicament");
            validateRequired(item.dosage(), 120, "Dosage");
            validateRequired(item.frequency(), 200, "Fréquence");
            validateRequired(item.duration(), 120, "Durée");
            validateRequired(item.route(), 100, "Voie d'administration");
            validateOptionalText(item.instructions(), 2_000, "Instructions");
        }
        return List.copyOf(items);
    }

    private void validateRequired(String value, int maxLength, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " est requis.");
        }
        if (value.length() > maxLength) {
            throw new IllegalArgumentException(label + " dépasse la longueur autorisée.");
        }
    }

    private void validateOptionalText(String value, int maxLength, String label) {
        if (value != null && value.length() > maxLength) {
            throw new IllegalArgumentException(label + " dépasse la longueur autorisée.");
        }
    }

    private String newReference() {
        return "CUR-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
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

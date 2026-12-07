package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.model.MedicalProfile;
import com.cabinet.cabinet.model.Patient;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MedicalRecordDAO {
    public List<Patient> findPatientsForDoctor(String doctorId) throws SQLException {
        String sql = "SELECT DISTINCT p.telephone, p.nom, p.prenom, p.date_naissance "
                + "FROM patient p JOIN rendez_vous r ON r.telephone_patient = p.telephone "
                + "WHERE r.matricule_medecin = ? AND r.statut <> 'Annulé' "
                + "UNION SELECT DISTINCT p.telephone, p.nom, p.prenom, p.date_naissance "
                + "FROM patient p JOIN consultation c ON c.telephone_patient = p.telephone "
                + "WHERE c.matricule_medecin = ? ORDER BY nom, prenom";
        List<Patient> patients = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, doctorId);
            statement.setString(2, doctorId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    patients.add(new Patient(result.getString("telephone"),
                            result.getString("nom"), result.getString("prenom"),
                            result.getDate("date_naissance").toLocalDate()));
                }
            }
        }
        return patients;
    }

    public boolean doctorHasPatientRelationship(
            Connection connection, String doctorId, String patientTelephone)
            throws SQLException {
        String sql = "SELECT 1 FROM rendez_vous WHERE matricule_medecin = ? "
                + "AND telephone_patient = ? AND statut <> 'Annulé' "
                + "UNION SELECT 1 FROM consultation "
                + "WHERE matricule_medecin = ? AND telephone_patient = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, doctorId);
            statement.setString(2, patientTelephone);
            statement.setString(3, doctorId);
            statement.setString(4, patientTelephone);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public MedicalProfile findProfile(String patientTelephone) throws SQLException {
        String sql = "SELECT telephone_patient, blood_group, known_allergies, "
                + "chronic_diseases, medical_history, clinical_observations "
                + "FROM patient_medical_record WHERE telephone_patient = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, patientTelephone);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? mapProfile(result) : new MedicalProfile(
                        patientTelephone, null, null, null, null, null);
            }
        }
    }

    public void saveProfile(Connection connection, MedicalProfile profile, int userId)
            throws SQLException {
        String sql = "INSERT INTO patient_medical_record "
                + "(telephone_patient,blood_group,known_allergies,chronic_diseases,"
                + "medical_history,clinical_observations,updated_by) VALUES (?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE blood_group=VALUES(blood_group),"
                + "known_allergies=VALUES(known_allergies),"
                + "chronic_diseases=VALUES(chronic_diseases),"
                + "medical_history=VALUES(medical_history),"
                + "clinical_observations=VALUES(clinical_observations),updated_by=VALUES(updated_by)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, profile.telephonePatient());
            statement.setString(2, profile.bloodGroup());
            statement.setString(3, profile.knownAllergies());
            statement.setString(4, profile.chronicDiseases());
            statement.setString(5, profile.medicalHistory());
            statement.setString(6, profile.clinicalObservations());
            statement.setInt(7, userId);
            statement.executeUpdate();
        }
    }

    public List<Consultation> findConsultations(
            String patientTelephone, String doctorId, LocalDate from, LocalDate to)
            throws SQLException {
        StringBuilder sql = new StringBuilder(selectConsultation()
                + " WHERE c.telephone_patient = ?");
        if (doctorId != null) sql.append(" AND c.matricule_medecin = ?");
        if (from != null) sql.append(" AND c.consultation_date >= ?");
        if (to != null) sql.append(" AND c.consultation_date < ?");
        sql.append(" ORDER BY c.consultation_date DESC, c.id DESC");
        List<Consultation> consultations = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int index = 1;
            statement.setString(index++, patientTelephone);
            if (doctorId != null) statement.setString(index++, doctorId);
            if (from != null) statement.setTimestamp(index++, Timestamp.valueOf(from.atStartOfDay()));
            if (to != null) statement.setTimestamp(index++, Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) consultations.add(mapConsultation(result));
            }
        }
        return consultations;
    }

    public Consultation findConsultation(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                selectConsultation() + " WHERE c.id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? mapConsultation(result) : null;
            }
        }
    }

    public long insertConsultation(Connection connection, Consultation consultation, int userId)
            throws SQLException {
        String sql = "INSERT INTO consultation (telephone_patient,matricule_medecin,"
                + "appointment_id,consultation_date,diagnosis,clinical_notes,"
                + "treatment_recommendations,follow_up_instructions,created_by) "
                + "VALUES (?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            bindConsultation(statement, consultation, userId);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Identifiant de consultation manquant.");
                return keys.getLong(1);
            }
        }
    }

    public void updateConsultation(Connection connection, Consultation consultation)
            throws SQLException {
        String sql = "UPDATE consultation SET consultation_date=?, diagnosis=?, "
                + "clinical_notes=?, treatment_recommendations=?, follow_up_instructions=? "
                + "WHERE id=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(consultation.consultationDate()));
            statement.setString(2, consultation.diagnosis());
            statement.setString(3, consultation.clinicalNotes());
            statement.setString(4, consultation.treatmentRecommendations());
            statement.setString(5, consultation.followUpInstructions());
            statement.setLong(6, consultation.id());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Consultation introuvable.");
            }
        }
    }

    public boolean isCompletedAppointment(
            Connection connection, int appointmentId, String patientTelephone, String doctorId)
            throws SQLException {
        String sql = "SELECT 1 FROM rendez_vous WHERE id=? AND telephone_patient=? "
                + "AND matricule_medecin=? AND statut='Effectué' FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, appointmentId);
            statement.setString(2, patientTelephone);
            statement.setString(3, doctorId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private String selectConsultation() {
        return "SELECT c.id,c.telephone_patient,c.matricule_medecin,c.appointment_id,"
                + "c.consultation_date,c.diagnosis,c.clinical_notes,"
                + "c.treatment_recommendations,c.follow_up_instructions,"
                + "m.nom AS doctor_last_name,m.prenom AS doctor_first_name,m.specialite "
                + "FROM consultation c JOIN medecin m "
                + "ON m.matricule=c.matricule_medecin";
    }

    private MedicalProfile mapProfile(ResultSet result) throws SQLException {
        return new MedicalProfile(result.getString("telephone_patient"),
                result.getString("blood_group"), result.getString("known_allergies"),
                result.getString("chronic_diseases"), result.getString("medical_history"),
                result.getString("clinical_observations"));
    }

    private Consultation mapConsultation(ResultSet result) throws SQLException {
        int appointment = result.getInt("appointment_id");
        Integer appointmentId = result.wasNull() ? null : appointment;
        return new Consultation(result.getLong("id"), result.getString("telephone_patient"),
                result.getString("matricule_medecin"), appointmentId,
                result.getTimestamp("consultation_date").toLocalDateTime(),
                result.getString("diagnosis"), result.getString("clinical_notes"),
                result.getString("treatment_recommendations"),
                result.getString("follow_up_instructions"),
                result.getString("doctor_last_name") + " "
                        + result.getString("doctor_first_name"),
                result.getString("specialite"));
    }

    private void bindConsultation(
            PreparedStatement statement, Consultation consultation, int userId)
            throws SQLException {
        statement.setString(1, consultation.telephonePatient());
        statement.setString(2, consultation.matriculeMedecin());
        if (consultation.appointmentId() == null) statement.setNull(3, java.sql.Types.INTEGER);
        else statement.setInt(3, consultation.appointmentId());
        statement.setTimestamp(4, Timestamp.valueOf(consultation.consultationDate()));
        statement.setString(5, consultation.diagnosis());
        statement.setString(6, consultation.clinicalNotes());
        statement.setString(7, consultation.treatmentRecommendations());
        statement.setString(8, consultation.followUpInstructions());
        statement.setInt(9, userId);
    }
}

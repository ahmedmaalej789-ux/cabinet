package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.model.Prescription;
import com.cabinet.cabinet.model.PrescriptionItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class PrescriptionDAO {
    public Consultation findConsultation(Connection connection, long id) throws SQLException {
        String sql = "SELECT c.id,c.telephone_patient,c.matricule_medecin,"
                + "c.appointment_id,c.consultation_date,c.diagnosis,c.clinical_notes,"
                + "c.treatment_recommendations,c.follow_up_instructions,"
                + "m.nom AS doctor_last_name,m.prenom AS doctor_first_name,m.specialite "
                + "FROM consultation c JOIN medecin m "
                + "ON m.matricule=c.matricule_medecin WHERE c.id=? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                int appointmentId = result.getInt("appointment_id");
                Integer appointment = result.wasNull() ? null : appointmentId;
                return new Consultation(result.getLong("id"),
                        result.getString("telephone_patient"),
                        result.getString("matricule_medecin"), appointment,
                        result.getTimestamp("consultation_date").toLocalDateTime(),
                        result.getString("diagnosis"), result.getString("clinical_notes"),
                        result.getString("treatment_recommendations"),
                        result.getString("follow_up_instructions"),
                        result.getString("doctor_last_name") + " "
                                + result.getString("doctor_first_name"),
                        result.getString("specialite"));
            }
        }
    }

    public Prescription findById(Connection connection, long id) throws SQLException {
        String sql = selectPrescription() + " WHERE pr.id=? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return mapPrescription(result, findItems(connection, id));
            }
        }
    }

    public List<Prescription> findByPatient(String telephone, String doctorId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(selectPrescription()
                + " WHERE pr.telephone_patient=?");
        if (doctorId != null) sql.append(" AND pr.matricule_medecin=?");
        sql.append(" ORDER BY pr.issued_at DESC,pr.id DESC");
        List<Prescription> prescriptions = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.setString(1, telephone);
            if (doctorId != null) statement.setString(2, doctorId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    long id = result.getLong("id");
                    prescriptions.add(mapPrescription(result, findItems(connection, id)));
                }
            }
        }
        return prescriptions;
    }

    public long insert(
            Connection connection, String reference, Consultation consultation,
            int userId, Long amendedId, String instructions,
            List<PrescriptionItem> items) throws SQLException {
        String sql = "INSERT INTO prescription (reference,consultation_id,telephone_patient,"
                + "matricule_medecin,created_by,amends_prescription_id,general_instructions,status) "
                + "VALUES (?,?,?,?,?,?,?,'ISSUED')";
        long id;
        try (PreparedStatement statement = connection.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, reference);
            statement.setLong(2, consultation.id());
            statement.setString(3, consultation.telephonePatient());
            statement.setString(4, consultation.matriculeMedecin());
            statement.setInt(5, userId);
            if (amendedId == null) statement.setNull(6, java.sql.Types.BIGINT);
            else statement.setLong(6, amendedId);
            statement.setString(7, instructions);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Identifiant d'ordonnance manquant.");
                id = keys.getLong(1);
            }
        }
        insertItems(connection, id, items);
        return id;
    }

    public void setStatus(Connection connection, long id, String expected, String status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE prescription SET status=? WHERE id=? AND status=?")) {
            statement.setString(1, status);
            statement.setLong(2, id);
            statement.setString(3, expected);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le statut de l'ordonnance a changé.");
            }
        }
    }

    private List<PrescriptionItem> findItems(Connection connection, long prescriptionId)
            throws SQLException {
        List<PrescriptionItem> items = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id,medication_name,dosage,frequency,duration,route,instructions "
                        + "FROM prescription_item WHERE prescription_id=? ORDER BY id")) {
            statement.setLong(1, prescriptionId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    items.add(new PrescriptionItem(result.getLong("id"),
                            result.getString("medication_name"), result.getString("dosage"),
                            result.getString("frequency"), result.getString("duration"),
                            result.getString("route"), result.getString("instructions")));
                }
            }
        }
        return items;
    }

    private void insertItems(
            Connection connection, long prescriptionId, List<PrescriptionItem> items)
            throws SQLException {
        String sql = "INSERT INTO prescription_item (prescription_id,medication_name,"
                + "dosage,frequency,duration,route,instructions) VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (PrescriptionItem item : items) {
                statement.setLong(1, prescriptionId);
                statement.setString(2, item.medicationName());
                statement.setString(3, item.dosage());
                statement.setString(4, item.frequency());
                statement.setString(5, item.duration());
                statement.setString(6, item.route());
                statement.setString(7, item.instructions());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private String selectPrescription() {
        return "SELECT pr.id,pr.reference,pr.consultation_id,pr.telephone_patient,"
                + "p.nom AS patient_last_name,p.prenom AS patient_first_name,"
                + "pr.matricule_medecin,m.nom AS doctor_last_name,m.prenom AS doctor_first_name,"
                + "m.specialite,c.consultation_date,pr.issued_at,pr.general_instructions,"
                + "pr.status,pr.amends_prescription_id FROM prescription pr "
                + "JOIN patient p ON p.telephone=pr.telephone_patient "
                + "JOIN medecin m ON m.matricule=pr.matricule_medecin "
                + "JOIN consultation c ON c.id=pr.consultation_id";
    }

    private Prescription mapPrescription(ResultSet result, List<PrescriptionItem> items)
            throws SQLException {
        long amendedValue = result.getLong("amends_prescription_id");
        Long amendedId = result.wasNull() ? null : amendedValue;
        return new Prescription(result.getLong("id"), result.getString("reference"),
                result.getLong("consultation_id"), result.getString("telephone_patient"),
                result.getString("patient_last_name") + " "
                        + result.getString("patient_first_name"),
                result.getString("matricule_medecin"),
                result.getString("doctor_last_name") + " "
                        + result.getString("doctor_first_name"),
                result.getString("specialite"),
                result.getTimestamp("consultation_date").toLocalDateTime(),
                result.getTimestamp("issued_at").toLocalDateTime(),
                result.getString("general_instructions"), result.getString("status"),
                amendedId, items);
    }
}

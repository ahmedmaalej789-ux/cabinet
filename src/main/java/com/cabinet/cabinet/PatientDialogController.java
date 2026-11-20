package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.model.Patient;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class PatientDialogController {
    @FXML private Label titleLabel, messageLabel;
    @FXML private TextField telephoneField, nomField, prenomField;
    @FXML private DatePicker datePicker;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final PatientDAO dao = new PatientDAO();
    private boolean editMode = false;
    private boolean saved = false;

    @FXML
    private void initialize() {
        // Type the date as jj/mm/aaaa or pick it in the calendar
        datePicker.setConverter(new StringConverter<>() {
            @Override public String toString(LocalDate d) { return d == null ? "" : FMT.format(d); }
            @Override public LocalDate fromString(String s) {
                try { return (s == null || s.isBlank()) ? null : LocalDate.parse(s.trim(), FMT); }
                catch (Exception e) { return null; }
            }
        });
    }

    public void setPatient(Patient p) {
        editMode = true;
        titleLabel.setText("Modifier le patient");
        telephoneField.setText(p.getTelephone());
        telephoneField.setDisable(true);   // the phone number is the ID, it never changes
        nomField.setText(p.getNom());
        prenomField.setText(p.getPrenom());
        datePicker.setValue(p.getDateNaissance());
    }

    public boolean isSaved() { return saved; }

    @FXML
    private void onEnregistrer() {
        LocalDate date = datePicker.getConverter().fromString(datePicker.getEditor().getText());

        if (telephoneField.getText().trim().isEmpty() || nomField.getText().trim().isEmpty()
                || prenomField.getText().trim().isEmpty()) {
            messageLabel.setText("Veuillez remplir tous les champs.");
            return;
        }
        if (date == null) {
            messageLabel.setText("Date invalide (format jj/mm/aaaa).");
            return;
        }
        if (date.isAfter(LocalDate.now())) {
            messageLabel.setText("La date de naissance ne peut pas être dans le futur.");
            return;
        }

        Patient p = new Patient(telephoneField.getText().trim(), nomField.getText().trim(),
                prenomField.getText().trim(), date);
        try {
            if (editMode) dao.update(p); else dao.insert(p);
            saved = true;
            close();
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                messageLabel.setText("Ce numéro de téléphone existe déjà.");
            } else {
                messageLabel.setText("Erreur de base de données.");
                e.printStackTrace();
            }
        }
    }

    @FXML private void onAnnuler() { close(); }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}
package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.service.PatientManagementService;
import javafx.fxml.FXML;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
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
    @FXML private Button saveButton;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final PatientManagementService patientService = new PatientManagementService();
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
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                if (editMode) patientService.update(p);
                else patientService.create(p);
                return null;
            }
        };
        saveButton.setDisable(true);
        messageLabel.setText("Enregistrement…");
        task.setOnSucceeded(event -> {
            saved = true;
            close();
        });
        task.setOnFailed(event -> {
            saveButton.setDisable(false);
            Throwable failure = task.getException();
            if (failure instanceof SQLException sql && sql.getErrorCode() == 1062) {
                messageLabel.setText("Ce numéro de téléphone existe déjà.");
            } else {
                messageLabel.setText(failure == null || failure.getMessage() == null
                        ? "Erreur d'enregistrement." : failure.getMessage());
                if (failure != null) failure.printStackTrace();
            }
        });
        Thread thread = new Thread(task, "patient-save");
        thread.setDaemon(true);
        thread.start();
    }

    @FXML private void onAnnuler() { close(); }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}
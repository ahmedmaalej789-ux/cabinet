package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.service.DoctorManagementService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.concurrent.Task;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.sql.SQLException;

public class MedecinDialogController {
    @FXML private Label titleLabel, messageLabel;
    @FXML private TextField matriculeField, nomField, prenomField, telephoneField;
    @FXML private ComboBox<String> specialiteBox;
    @FXML private Button saveButton;

    private final DoctorManagementService doctorService = new DoctorManagementService();
    private boolean editMode = false;
    private boolean saved = false;

    @FXML
    private void initialize() {
        specialiteBox.setItems(FXCollections.observableArrayList(
                "Généraliste", "Cardiologue", "Pédiatre", "Dermatologue",
                "Ophtalmologue", "Gynécologue", "Dentiste"));
    }

    // Called by the list page when editing an existing doctor
    public void setMedecin(Medecin m) {
        editMode = true;
        titleLabel.setText("Modifier le médecin");
        matriculeField.setText(m.getMatricule());
        matriculeField.setDisable(true);   // the matricule is the ID, it never changes
        nomField.setText(m.getNom());
        prenomField.setText(m.getPrenom());
        specialiteBox.setValue(m.getSpecialite());
        telephoneField.setText(m.getTelephone());
    }

    public boolean isSaved() { return saved; }

    @FXML
    private void onEnregistrer() {
        String specialite = specialiteBox.getEditor().getText();
        specialite = specialite == null ? "" : specialite.trim();

        if (matriculeField.getText().trim().isEmpty() || nomField.getText().trim().isEmpty()
                || prenomField.getText().trim().isEmpty() || specialite.isEmpty()
                || telephoneField.getText().trim().isEmpty()) {
            messageLabel.setText("Veuillez remplir tous les champs.");
            return;
        }

        Medecin m = new Medecin(matriculeField.getText().trim(), nomField.getText().trim(),
                prenomField.getText().trim(), specialite, telephoneField.getText().trim());
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                if (editMode) doctorService.update(m);
                else doctorService.create(m);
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
                messageLabel.setText("Ce matricule existe déjà.");
            } else {
                messageLabel.setText(failure == null || failure.getMessage() == null
                        ? "Erreur d'enregistrement." : failure.getMessage());
                if (failure != null) failure.printStackTrace();
            }
        });
        Thread thread = new Thread(task, "doctor-save");
        thread.setDaemon(true);
        thread.start();
    }

    @FXML private void onAnnuler() { close(); }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}
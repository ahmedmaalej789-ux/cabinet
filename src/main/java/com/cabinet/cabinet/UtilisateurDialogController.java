package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.UtilisateurService;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.sql.SQLException;

public class UtilisateurDialogController {
    @FXML private Label titleLabel, subtitleLabel, passwordLabel, messageLabel, doctorHintLabel;
    @FXML private TextField usernameField, nomField;
    @FXML private PasswordField passwordField, confirmField;
    @FXML private ComboBox<Role> roleBox;
    @FXML private ComboBox<Medecin> doctorBox;
    @FXML private VBox doctorSection;
    @FXML private Button saveButton;

    private final UtilisateurService service = new UtilisateurService();
    private Utilisateur editing;
    private boolean saved;
    private boolean loadingDoctors;

    @FXML
    private void initialize() {
        roleBox.setItems(FXCollections.observableArrayList(Role.values()));
        roleBox.setConverter(new StringConverter<>() {
            @Override public String toString(Role role) {
                return role == null ? "" : role.getLabel();
            }
            @Override public Role fromString(String value) { return null; }
        });
        doctorBox.setConverter(new StringConverter<>() {
            @Override public String toString(Medecin doctor) {
                if (doctor == null) return "";
                String specialty = doctor.getSpecialite() == null
                        ? "" : " — " + doctor.getSpecialite();
                return "Dr. " + doctor.getNom() + " " + doctor.getPrenom() + specialty;
            }
            @Override public Medecin fromString(String value) { return null; }
        });
        roleBox.valueProperty().addListener((observable, oldRole, role) -> {
            boolean isDoctor = role == Role.DOCTOR;
            doctorSection.setVisible(isDoctor);
            doctorSection.setManaged(isDoctor);
            if (!isDoctor) {
                doctorBox.getSelectionModel().clearSelection();
                doctorHintLabel.setText("");
            } else {
                loadEligibleDoctors();
            }
        });
        roleBox.setValue(Role.SECRETARY);
    }

    public void setUtilisateur(Utilisateur utilisateur) {
        editing = utilisateur;
        titleLabel.setText("Modifier l'utilisateur");
        subtitleLabel.setText("Modifiez les informations du compte en toute sécurité");
        passwordLabel.setText("Nouveau mot de passe (facultatif)");
        saveButton.setText("Enregistrer les modifications");
        passwordField.setPromptText("Laisser vide pour conserver");
        usernameField.setText(utilisateur.getUsername());
        nomField.setText(utilisateur.getNomComplet());
        roleBox.setValue(utilisateur.getRole());
        if (utilisateur.getRole() == Role.DOCTOR) loadEligibleDoctors();
    }

    public boolean isSaved() {
        return saved;
    }

    @FXML
    private void onEnregistrer() {
        if (loadingDoctors) return;

        String password = passwordField.getText();
        String confirmation = confirmField.getText();
        if (editing == null && password.isEmpty()) {
            showMessage("Le mot de passe est obligatoire.");
            return;
        }
        if (!password.equals(confirmation)) {
            showMessage("Les mots de passe ne correspondent pas.");
            return;
        }
        Role role = roleBox.getValue() == null ? Role.SECRETARY : roleBox.getValue();
        Medecin doctor = doctorBox.getValue();
        String doctorId = doctor == null ? null : doctor.getMatricule();
        if (role == Role.DOCTOR && doctorId == null) {
            showMessage("Sélectionnez un médecin associé au compte.");
            return;
        }
        String username = usernameField.getText();
        String fullName = nomField.getText();
        saveButton.setDisable(true);
        messageLabel.setText("");

        Task<Void> saveTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                if (editing == null) {
                    service.createUser(username, fullName, password, confirmation, role, doctorId);
                } else {
                    service.updateUser(new Utilisateur(
                            editing.getId(), username, fullName, role, doctorId),
                            password, confirmation);
                }
                return null;
            }
        };
        saveTask.setOnSucceeded(event -> {
            saved = true;
            close();
        });
        saveTask.setOnFailed(event -> {
            saveButton.setDisable(false);
            Throwable failure = saveTask.getException();
            showMessage(failure == null || failure.getMessage() == null
                    ? "Impossible d'enregistrer le compte." : failure.getMessage());
        });
        Thread worker = new Thread(saveTask, "user-account-save");
        worker.setDaemon(true);
        worker.start();
    }

    private void loadEligibleDoctors() {
        if (loadingDoctors || roleBox.getValue() != Role.DOCTOR) return;
        loadingDoctors = true;
        doctorBox.setDisable(true);
        doctorHintLabel.setText("Chargement des médecins disponibles…");
        int exceptUserId = editing == null ? 0 : editing.getId();

        Task<java.util.List<Medecin>> loadTask = new Task<>() {
            @Override
            protected java.util.List<Medecin> call() throws SQLException {
                return service.listEligibleDoctors(exceptUserId);
            }
        };
        loadTask.setOnSucceeded(event -> {
            loadingDoctors = false;
            doctorBox.setDisable(false);
            doctorBox.setItems(FXCollections.observableArrayList(loadTask.getValue()));
            if (editing != null && editing.getMatriculeMedecin() != null) {
                doctorBox.getItems().stream()
                        .filter(doctor -> doctor.getMatricule()
                                .equals(editing.getMatriculeMedecin()))
                        .findFirst().ifPresent(doctorBox::setValue);
            }
            doctorHintLabel.setText(doctorBox.getItems().isEmpty()
                    ? "Aucun médecin disponible pour un nouveau compte."
                    : "Chaque médecin ne peut être associé qu'à un seul compte.");
        });
        loadTask.setOnFailed(event -> {
            loadingDoctors = false;
            doctorBox.setDisable(false);
            doctorHintLabel.setText("Impossible de charger les médecins.");
            showMessage(loadTask.getException() == null
                    ? "Impossible de charger les médecins."
                    : loadTask.getException().getMessage());
        });
        Thread worker = new Thread(loadTask, "eligible-doctors-load");
        worker.setDaemon(true);
        worker.start();
    }

    private void showMessage(String message) {
        messageLabel.setText(message == null ? "Une erreur est survenue." : message);
    }

    @FXML
    private void onAnnuler() {
        close();
    }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}

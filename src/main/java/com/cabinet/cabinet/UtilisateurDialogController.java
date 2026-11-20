package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.UtilisateurService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.sql.SQLException;

public class UtilisateurDialogController {
    @FXML private Label titleLabel, subtitleLabel, passwordLabel, messageLabel;
    @FXML private TextField usernameField, nomField;
    @FXML private PasswordField passwordField, confirmField;
    @FXML private ComboBox<Role> roleBox;

    private final UtilisateurService service = new UtilisateurService();
    private Utilisateur editing;
    private boolean saved = false;

    @FXML
    private void initialize() {
        roleBox.setItems(FXCollections.observableArrayList(Role.values()));
        roleBox.setConverter(new StringConverter<>() {
            @Override public String toString(Role r) { return r == null ? "" : r.getLabel(); }
            @Override public Role fromString(String s) { return null; }
        });
        roleBox.setValue(Role.SECRETARY);
    }

    public void setUtilisateur(Utilisateur u) {
        editing = u;
        titleLabel.setText("Modifier l'utilisateur");
        subtitleLabel.setText("Laissez le mot de passe vide pour le conserver");
        passwordLabel.setText("Nouveau mot de passe");
        usernameField.setText(u.getUsername());
        nomField.setText(u.getNomComplet());
        roleBox.setValue(u.getRole());
    }

    public boolean isSaved() { return saved; }

    @FXML
    private void onEnregistrer() {
        String password = passwordField.getText();
        if (!password.equals(confirmField.getText())) {
            messageLabel.setText("Les mots de passe ne correspondent pas.");
            return;
        }
        if (editing == null && password.isEmpty()) {
            messageLabel.setText("Le mot de passe est obligatoire.");
            return;
        }

        String username = usernameField.getText();
        String nom = nomField.getText();
        Role role = roleBox.getValue() != null ? roleBox.getValue() : Role.SECRETARY;

        try {
            if (editing == null) {
                service.createUser(username, nom, password, role);
            } else {
                service.updateUser(new Utilisateur(editing.getId(), username, nom, role), password);
            }
            saved = true;
            close();
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            messageLabel.setText(e.getMessage());
        } catch (SQLException e) {
            messageLabel.setText("Erreur de base de données.");
            e.printStackTrace();
        }
    }

    @FXML private void onAnnuler() { close(); }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}
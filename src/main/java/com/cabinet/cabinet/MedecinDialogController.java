package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.model.Medecin;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.sql.SQLException;

public class MedecinDialogController {
    @FXML private Label titleLabel, messageLabel;
    @FXML private TextField matriculeField, nomField, prenomField, telephoneField;
    @FXML private ComboBox<String> specialiteBox;

    private final MedecinDAO dao = new MedecinDAO();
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
        try {
            if (editMode) dao.update(m); else dao.insert(m);
            saved = true;
            close();
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                messageLabel.setText("Ce matricule existe déjà.");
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
package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.UtilisateurDAO;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.ThemeManager;
import com.cabinet.cabinet.service.UserSession;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

public class LoginController {
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    @FXML
    private void initialize() {
        ThemeManager.getInstance(); // starts the app-wide theme handling
    }

    @FXML
    private void onLogin() {
        String u = usernameField.getText().trim();
        String p = passwordField.getText();

        if (u.isEmpty() || p.isEmpty()) {
            errorLabel.setText("Veuillez remplir tous les champs.");
            errorLabel.setVisible(true);
            return;
        }

        try {
            Optional<Utilisateur> user = utilisateurDAO.authenticateUser(u, p);
            if (user.isPresent()) {
                UserSession.getInstance().login(user.get());
                errorLabel.setVisible(false);
                try {
                    FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("main-view.fxml"));
                    Stage stage = (Stage) usernameField.getScene().getWindow();
                    stage.setScene(new Scene(loader.load(), 1180, 740));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            } else {
                errorLabel.setText("Identifiants incorrects.");
                errorLabel.setVisible(true);
            }
        } catch (SQLException e) {
            errorLabel.setText("Erreur de connexion à la base de données.");
            errorLabel.setVisible(true);
            e.printStackTrace();
        }
    }
}
package com.cabinet.cabinet;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import com.cabinet.cabinet.dao.UtilisateurDAO;
import java.sql.SQLException;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.io.IOException;

public class LoginController {
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    @FXML
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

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
            if (utilisateurDAO.authenticate(u, p)) {
                errorLabel.setVisible(false);
                try {
                    FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("main-view.fxml"));
                    Stage stage = (Stage) usernameField.getScene().getWindow();
                    stage.setScene(new Scene(loader.load(), 1100, 700));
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
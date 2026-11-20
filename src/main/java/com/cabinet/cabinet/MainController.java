package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.ThemeManager;
import com.cabinet.cabinet.service.UserSession;
import javafx.animation.FadeTransition;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;

public class MainController {
    @FXML private StackPane contentArea;
    @FXML private Button btnRdv, btnCalendar, btnDashboard, btnNotifications,
            btnPatients, btnMedecins, btnUtilisateurs, themeToggle;
    @FXML private Label pageTitle, pageSubtitle, userNameLabel, userRoleLabel, userAvatarLabel;

    private Button[] railButtons;

    @FXML
    private void initialize() {
        railButtons = new Button[]{btnRdv, btnCalendar, btnDashboard, btnNotifications,
                btnPatients, btnMedecins, btnUtilisateurs};

        ThemeManager theme = ThemeManager.getInstance();
        updateThemeIcon();
        theme.themeProperty().addListener((obs, o, n) -> updateThemeIcon());

        UserSession session = UserSession.getInstance();
        Utilisateur user = session.getCurrentUser();
        if (user != null) {
            String name = user.getNomComplet();
            userNameLabel.setText(name);
            userRoleLabel.setText(user.getRole().getLabel().toUpperCase());
            userAvatarLabel.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        }

        if (!session.isAdmin()) {
            hide(btnMedecins);
            hide(btnUtilisateurs);
        }

        showRdv();
    }

    private void hide(Button b) {
        b.setVisible(false);
        b.setManaged(false);
    }

    @FXML private void showRdv() {
        loadPage("rdv-view.fxml", btnRdv, "Rendez-vous", "Planning et suivi des consultations");
    }

    @FXML private void showCalendar() {
        loadPage("calendar-view.fxml", btnCalendar, "Calendrier",
                "Agenda journalier et hebdomadaire");
    }

    @FXML private void showDashboard() {
        loadPage("dashboard-view.fxml", btnDashboard, "Tableau de bord",
                "Statistiques et activité du cabinet");
    }

    @FXML private void showNotifications() {
        loadPage("notifications-view.fxml", btnNotifications, "Notifications",
                "Messages internes et rappels");
    }

    @FXML private void showPatients() {
        loadPage("patients-view.fxml", btnPatients, "Patients", "Dossiers et coordonnées des patients");
    }

    @FXML private void showMedecins() {
        if (!UserSession.getInstance().isAdmin()) return;
        loadPage("medecins-view.fxml", btnMedecins, "Médecins", "Corps médical et spécialités");
    }

    @FXML private void showUtilisateurs() {
        if (!UserSession.getInstance().isAdmin()) return;
        loadPage("utilisateurs-view.fxml", btnUtilisateurs, "Utilisateurs", "Comptes administrateurs et secrétaires");
    }

    private void loadPage(String fxml, Button active, String title, String subtitle) {
        try {
            Node page = new FXMLLoader(HelloApplication.class.getResource(fxml)).load();
            contentArea.getChildren().setAll(page);
            pageTitle.setText(title);
            pageSubtitle.setText(subtitle);
            for (Button b : railButtons) {
                b.getStyleClass().remove("rail-active");
            }
            active.getStyleClass().add("rail-active");

            FadeTransition fade = new FadeTransition(Duration.millis(180), page);
            fade.setFromValue(0);
            fade.setToValue(1);
            fade.play();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void updateThemeIcon() {
        themeToggle.setText(ThemeManager.getInstance().isDark() ? "☀" : "☾");
    }

    @FXML
    private void onToggleTheme() {
        ThemeManager.getInstance().toggleTheme();
    }

    @FXML
    private void onLogout() throws IOException {
        UserSession.getInstance().logout();
        FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("login-view.fxml"));
        Stage stage = (Stage) contentArea.getScene().getWindow();
        stage.setScene(new Scene(loader.load(), 1180, 740));
    }
}
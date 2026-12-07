package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.ThemeManager;
import com.cabinet.cabinet.service.UserSession;
import com.cabinet.cabinet.service.AuditService;
import com.cabinet.cabinet.util.UiMotion;
import javafx.animation.RotateTransition;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.sql.SQLException;

public class MainController {
    @FXML private StackPane contentArea;
    @FXML private Button btnAccueil, btnRdv, btnCalendar, btnNotifications,
            btnPatients, btnMedecins, btnUtilisateurs, btnMedicalRecords,
            btnPrescriptions, btnDoctorAnalytics, btnAudit, themeToggle, logoutButton;
    @FXML private Label pageTitle, pageSubtitle, userNameLabel, userRoleLabel, userAvatarLabel;

    private Button[] railButtons;
    private final AuditService auditService = new AuditService();
    private String pendingMedicalPatient;
    private String pendingPrescriptionPatient;

    @FXML
    private void initialize() {
        railButtons = new Button[]{btnAccueil, btnRdv, btnCalendar, btnNotifications,
                btnPatients, btnMedecins, btnUtilisateurs, btnMedicalRecords,
                btnPrescriptions, btnDoctorAnalytics, btnAudit};
        for (Button button : railButtons) {
            UiMotion.installHoverEffects(button);
        }

        UiMotion.installHoverEffects(themeToggle);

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

        if (session.isSecretary()) {
            hide(btnMedicalRecords);
            hide(btnPrescriptions);
            hide(btnDoctorAnalytics);
            hide(btnAudit);
            showAccueil();
        } else if (session.isDoctor()) {
            hide(btnAccueil);
            hide(btnRdv);
            hide(btnCalendar);
            hide(btnNotifications);
            hide(btnPatients);
            hide(btnDoctorAnalytics);
            hide(btnAudit);
            showMedicalRecords();
        } else {
            showAccueil();
        }
    }

    private void hide(Button b) {
        b.setVisible(false);
        b.setManaged(false);
    }

    private boolean canManageAppointments() {
        UserSession session = UserSession.getInstance();
        return session.isAdmin() || session.isSecretary();
    }

    @FXML private void showRdv() {
        if (!canManageAppointments()) return;
        loadPage("rdv-view.fxml", btnRdv, "Rendez-vous", "Planning et suivi des consultations");
    }

    @FXML private void showAccueil() {
        if (!canManageAppointments()) return;
        loadPage("accueil-view.fxml", btnAccueil, "Accueil",
                "Votre espace de pilotage quotidien");
    }

    @FXML private void showCalendar() {
        if (!canManageAppointments()) return;
        loadPage("calendar-view.fxml", btnCalendar, "Calendrier",
                "Agenda journalier et hebdomadaire");
    }

    @FXML private void showNotifications() {
        if (!canManageAppointments()) return;
        loadPage("notifications-view.fxml", btnNotifications, "Notifications",
                "Messages internes et rappels");
    }

    @FXML private void showPatients() {
        if (!UserSession.getInstance().isAdmin()
                && !UserSession.getInstance().isSecretary()) return;
        loadPage("patients-view.fxml", btnPatients, "Patients", "Dossiers et coordonnées des patients");
    }

    @FXML private void showMedecins() {
        if (!UserSession.getInstance().isAdmin()) return;
        loadPage("medecins-view.fxml", btnMedecins, "Médecins", "Corps médical et spécialités");
    }

    @FXML private void showUtilisateurs() {
        if (!UserSession.getInstance().isAdmin()) return;
        loadPage("utilisateurs-view.fxml", btnUtilisateurs, "Utilisateurs",
                "Gestion des comptes administrateurs, secrétaires et médecins");
    }

    @FXML private void showMedicalRecords() {
        if (!UserSession.getInstance().isAdmin()
                && !UserSession.getInstance().isDoctor()) return;
        loadPage("medical-records-view.fxml", btnMedicalRecords,
                "Dossier médical", "Profil clinique et consultations");
    }

    @FXML private void showPrescriptions() {
        if (!UserSession.getInstance().isAdmin()
                && !UserSession.getInstance().isDoctor()) return;
        loadPage("prescriptions-view.fxml", btnPrescriptions,
                "Ordonnances", "Historique et prescriptions médicales");
    }

    @FXML private void showDoctorAnalytics() {
        if (!UserSession.getInstance().isAdmin()) return;
        loadPage("doctor-analytics-view.fxml", btnDoctorAnalytics,
                "Statistiques médecins", "Activité et utilisation des créneaux");
    }

    @FXML private void showAudit() {
        if (!UserSession.getInstance().isAdmin()) return;
        loadPage("audit-view.fxml", btnAudit, "Journal d'audit",
                "Historique des actions et opérations sensibles");
    }

    private void loadPage(String fxml, Button active, String title, String subtitle) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource(fxml));
            Node page = loader.load();
            contentArea.getChildren().setAll(page);
            pageTitle.setText(title);
            pageSubtitle.setText(subtitle);
            for (Button b : railButtons) {
                b.getStyleClass().remove("rail-active");
            }
            active.getStyleClass().add("rail-active");

            if (loader.getController() instanceof AccueilController accueil) {
                accueil.setNavigationCallbacks(
                        this::showNotifications,
                        this::showRdv);
            }
            if (loader.getController() instanceof PatientsController patients) {
                patients.setMedicalRecordCallback(this::openMedicalRecord);
            }
            if (loader.getController() instanceof MedicalRecordsController records) {
                records.setInitialPatientTelephone(pendingMedicalPatient);
                records.setPrescriptionsCallback(this::openPrescriptions);
                pendingMedicalPatient = null;
            }
            if (loader.getController() instanceof PrescriptionsController prescriptions) {
                prescriptions.setInitialPatientTelephone(pendingPrescriptionPatient);
                pendingPrescriptionPatient = null;
            }

            UiMotion.selectNavigationButton(active);
            UiMotion.revealPage(page);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void openMedicalRecord(String patientTelephone) {
        if (!UserSession.getInstance().isAdmin()) return;
        pendingMedicalPatient = patientTelephone;
        showMedicalRecords();
    }

    private void openPrescriptions(String patientTelephone) {
        pendingPrescriptionPatient = patientTelephone;
        showPrescriptions();
    }

    private void updateThemeIcon() {
        themeToggle.setText(ThemeManager.getInstance().isDark() ? "☀" : "☾");
        RotateTransition rotate = new RotateTransition(Duration.millis(220), themeToggle);
        rotate.setByAngle(180);
        rotate.setInterpolator(javafx.animation.Interpolator.EASE_BOTH);
        rotate.play();
    }

    @FXML
    private void onToggleTheme() {
        ThemeManager.getInstance().toggleTheme();
    }

    @FXML
    private void onLogout() {
        logoutButton.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                auditService.record("LOGOUT", "SESSION",
                        Integer.toString(UserSession.getInstance()
                                .getCurrentUser().getId()), "Déconnexion");
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            UserSession.getInstance().logout();
            try {
                FXMLLoader loader = new FXMLLoader(
                        HelloApplication.class.getResource("login-view.fxml"));
                Stage stage = (Stage) contentArea.getScene().getWindow();
                stage.setScene(new Scene(loader.load(), 1180, 740));
            } catch (IOException exception) {
                new Alert(Alert.AlertType.ERROR,
                        "Impossible d'ouvrir l'écran de connexion : "
                                + exception.getMessage(), ButtonType.OK).showAndWait();
            }
        });
        task.setOnFailed(event -> {
            logoutButton.setDisable(false);
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "La déconnexion n'a pas été effectuée car l'action n'a pas pu "
                            + "être enregistrée dans le journal d'audit.\n"
                            + task.getException().getMessage(),
                    ButtonType.OK);
            alert.setHeaderText("Journal d'audit indisponible");
            alert.showAndWait();
        });
        Thread thread = new Thread(task, "audit-logout");
        thread.setDaemon(true);
        thread.start();
    }
}
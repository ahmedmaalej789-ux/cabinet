package com.cabinet.cabinet;

import com.cabinet.cabinet.model.AccueilOverview;
import com.cabinet.cabinet.model.AppointmentRecommendation;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.AccueilService;
import com.cabinet.cabinet.service.AppointmentOptimizerService;
import com.cabinet.cabinet.service.UserSession;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class AccueilController {
    @FXML private Label welcomeLabel, dateLabel, statusLabel, todayCountLabel,
            upcomingCountLabel, completedCountLabel, cancelledCountLabel,
            doctorCountLabel, appointmentEmptyLabel,
            insightStatusLabel;
    @FXML private Button doctorCountCard, doctorQuickAction, unreadLabel;
    @FXML private VBox appointmentsBox, recommendationsBox;

    private final AccueilService accueilService = new AccueilService();
    private final AppointmentOptimizerService optimizerService =
            new AppointmentOptimizerService();
    private final Set<Integer> rejectedRecommendations = new HashSet<>();
    private List<AppointmentRecommendation> recommendations = List.of();
    private Runnable openNotifications = () -> {};
    private Runnable openAppointments = () -> {};

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    @FXML
    private void initialize() {
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        welcomeLabel.setText(user == null || user.getNomComplet().isBlank()
                ? "Bienvenue" : "Bonjour, " + user.getNomComplet());
        dateLabel.setText(LocalDate.now().format(DATE_FORMAT));
        if (!UserSession.getInstance().isAdmin()) {
            doctorCountCard.setVisible(false);
            doctorCountCard.setManaged(false);
            doctorQuickAction.setVisible(false);
            doctorQuickAction.setManaged(false);
        }
        loadOverview();
        loadRecommendations();
    }

    void setNavigationCallbacks(Runnable notifications, Runnable appointments) {
        openNotifications = notifications;
        openAppointments = appointments;
    }

    @FXML
    private void onRefresh() {
        dateLabel.setText(LocalDate.now().format(DATE_FORMAT));
        loadOverview();
        loadRecommendations();
    }

    @FXML
    private void onOpenNotifications() {
        openNotifications.run();
    }

    @FXML
    private void onOpenAppointments() {
        openAppointments.run();
    }

    @FXML
    private void onAddAppointment() {
        openDialog("rdv-dialog.fxml", "Nouveau rendez-vous", null);
    }

    @FXML
    private void onAddPatient() {
        openDialog("patient-dialog.fxml", "Ajouter un patient", null);
    }

    @FXML
    private void onAddDoctor() {
        if (UserSession.getInstance().isAdmin()) {
            openDialog("medecin-dialog.fxml", "Ajouter un médecin", null);
        }
    }

    private void loadOverview() {
        statusLabel.setText("Actualisation des données…");
        Task<AccueilOverview> task = new Task<>() {
            @Override
            protected AccueilOverview call() throws SQLException {
                return accueilService.loadOverview();
            }
        };
        task.setOnSucceeded(event -> {
            renderOverview(task.getValue());
            statusLabel.setText("Données actualisées");
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Impossible de charger les données");
            showError("Accueil indisponible", task.getException());
        });
        start(task, "accueil-overview");
    }

    private void renderOverview(AccueilOverview overview) {
        todayCountLabel.setText(Integer.toString(overview.todayAppointments()));
        upcomingCountLabel.setText(Integer.toString(overview.upcomingAppointments()));
        completedCountLabel.setText(Integer.toString(overview.completedAppointments()));
        cancelledCountLabel.setText(Integer.toString(overview.cancelledAppointments()));
        if (UserSession.getInstance().isAdmin()) {
            doctorCountLabel.setText(Integer.toString(overview.totalDoctors()));
        }
        unreadLabel.setText(overview.unreadNotifications() == 1
                ? "1 notification non lue"
                : overview.unreadNotifications() + " notifications non lues");

        appointmentsBox.getChildren().clear();
        appointmentEmptyLabel.setVisible(overview.todayUpcoming().isEmpty());
        appointmentEmptyLabel.setManaged(overview.todayUpcoming().isEmpty());
        for (RendezVous appointment : overview.todayUpcoming()) {
            HBox row = new HBox(12);
            row.getStyleClass().add("accueil-appointment-row");
            Label time = new Label(appointment.getDateHeure()
                    .format(DateTimeFormatter.ofPattern("HH:mm")));
            time.getStyleClass().add("accueil-appointment-time");
            VBox details = new VBox(3);
            Label patient = new Label(appointment.getPatientNom());
            patient.getStyleClass().add("accueil-appointment-name");
            Label doctor = new Label(appointment.getMedecinNom() + " · "
                    + appointment.getSpecialite());
            doctor.getStyleClass().add("accueil-appointment-meta");
            details.getChildren().addAll(patient, doctor);
            HBox.setHgrow(details, javafx.scene.layout.Priority.ALWAYS);
            Button open = new Button("Ouvrir");
            open.getStyleClass().add("small-button");
            open.setOnAction(event -> openAppointment(appointment));
            row.getChildren().addAll(time, details, open);
            appointmentsBox.getChildren().add(row);
        }
    }

    private void loadRecommendations() {
        insightStatusLabel.setText("Analyse du planning…");
        Task<List<AppointmentRecommendation>> task = new Task<>() {
            @Override
            protected List<AppointmentRecommendation> call() throws SQLException {
                LocalDate from = LocalDate.now();
                return optimizerService.getRecommendations(from, from.plusDays(13));
            }
        };
        task.setOnSucceeded(event -> {
            recommendations = task.getValue();
            renderRecommendations();
        });
        task.setOnFailed(event -> {
            insightStatusLabel.setText("Analyse indisponible");
            showError("Impossible d'analyser le planning", task.getException());
        });
        start(task, "appointment-insights");
    }

    private void renderRecommendations() {
        recommendationsBox.getChildren().clear();
        List<AppointmentRecommendation> visible = recommendations.stream()
                .filter(item -> !rejectedRecommendations.contains(item.appointmentId()))
                .toList();
        insightStatusLabel.setText(visible.isEmpty()
                ? "Aucune amélioration sûre détectée pour les 14 prochains jours."
                : visible.size() + " suggestion(s) de rééquilibrage");
        for (AppointmentRecommendation recommendation : visible) {
            VBox card = new VBox(8);
            card.getStyleClass().add("accueil-insight-card");
            Label heading = new Label(recommendation.patientName() + " · "
                    + recommendation.doctorName());
            heading.getStyleClass().add("accueil-insight-heading");
            Label move = new Label(recommendation.originalTime().format(DATE_TIME_FORMAT)
                    + "  →  " + recommendation.proposedTime().format(DATE_TIME_FORMAT));
            move.getStyleClass().add("accueil-insight-move");
            Label reason = new Label(recommendation.reason()
                    + " Gain estimé : " + recommendation.estimatedLoadImprovement()
                    + " rendez-vous d'écart en moins.");
            reason.getStyleClass().add("accueil-insight-reason");
            reason.setWrapText(true);
            HBox actions = new HBox(8);
            Button accept = new Button("Confirmer le déplacement");
            accept.getStyleClass().add("small-button");
            accept.setOnAction(event -> confirmRecommendation(recommendation));
            Button reject = new Button("Ignorer");
            reject.getStyleClass().add("secondary-button");
            reject.setOnAction(event -> {
                rejectedRecommendations.add(recommendation.appointmentId());
                renderRecommendations();
            });
            actions.getChildren().addAll(accept, reject);
            card.getChildren().addAll(heading, move, reason, actions);
            recommendationsBox.getChildren().add(card);
        }
    }

    private void confirmRecommendation(AppointmentRecommendation recommendation) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Déplacer le rendez-vous de " + recommendation.patientName()
                        + " du " + recommendation.originalTime().format(DATE_TIME_FORMAT)
                        + " au " + recommendation.proposedTime().format(DATE_TIME_FORMAT)
                        + " ? La disponibilité sera vérifiée à nouveau avant l'enregistrement.",
                ButtonType.YES, ButtonType.NO);
        confirmation.setHeaderText("Confirmer le déplacement");
        if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                optimizerService.applyRecommendation(recommendation);
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            rejectedRecommendations.add(recommendation.appointmentId());
            loadOverview();
            loadRecommendations();
        });
        task.setOnFailed(event -> {
            showError("Le rendez-vous n'a pas été déplacé", task.getException());
            loadRecommendations();
        });
        start(task, "appointment-reschedule");
    }

    private void openAppointment(RendezVous appointment) {
        openDialog("rdv-dialog.fxml", "Détails du rendez-vous", loader -> {
            RdvDialogController controller = loader.getController();
            controller.setRdv(appointment);
        });
    }

    private void openDialog(
            String fxml, String title, Consumer<FXMLLoader> configure) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource(fxml));
            Scene scene = new Scene(loader.load());
            if (configure != null) configure.accept(loader);
            Stage dialog = new Stage();
            dialog.initOwner(appointmentsBox.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(title);
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();
            Object controller = loader.getController();
            if (controller instanceof RdvDialogController rdv && rdv.isSaved()
                    || controller instanceof PatientDialogController patient
                    && patient.isSaved()
                    || controller instanceof MedecinDialogController doctor
                    && doctor.isSaved()) {
                loadOverview();
                loadRecommendations();
            }
        } catch (IOException e) {
            showError("Impossible d'ouvrir la fenêtre", e);
        }
    }

    private <T> void start(Task<T> task, String threadName) {
        Thread thread = new Thread(task, threadName);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String title, Throwable error) {
        String message = error == null || error.getMessage() == null
                ? "Une erreur inattendue s'est produite." : error.getMessage();
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText(title);
        alert.showAndWait();
    }
}

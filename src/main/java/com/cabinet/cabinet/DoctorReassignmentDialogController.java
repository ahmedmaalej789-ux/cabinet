package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.DoctorReassignmentService;
import com.cabinet.cabinet.service.ReassignmentItem;
import com.cabinet.cabinet.service.ReassignmentPlan;
import com.cabinet.cabinet.service.UnassignedAppointment;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;

public class DoctorReassignmentDialogController {

    public record AppointmentRow(
            RendezVous appointment,
            String dateHeureStr,
            String patientStr,
            String statutStr,
            String destinationOrReason,
            boolean isConflict
    ) {}

    @FXML private Label titleLabel, subtitleLabel;
    @FXML private HBox statusBanner;
    @FXML private StackPane statusIconWrapper;
    @FXML private Label statusIconText, bannerTitle, bannerMessage, tableHeaderLabel;
    @FXML private Button btnEditSelected, btnCancel, btnConfirm;

    @FXML private TableView<AppointmentRow> appointmentsTable;
    @FXML private TableColumn<AppointmentRow, String> colDateHeure, colPatient, colStatut, colReplacementOrReason;

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DoctorReassignmentService reassignmentService = new DoctorReassignmentService();
    private final ObservableList<AppointmentRow> tableData = FXCollections.observableArrayList();

    private Medecin doctorToDelete;
    private ReassignmentPlan currentPlan;
    private boolean completed = false;

    @FXML
    private void initialize() {
        colDateHeure.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().dateHeureStr()));
        colPatient.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().patientStr()));
        colStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().statutStr()));
        colReplacementOrReason.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().destinationOrReason()));

        // Style the status and destination column
        colStatut.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                if (empty || statut == null) {
                    setGraphic(null);
                } else {
                    String css = switch (statut) {
                        case "Effectué" -> "badge-effectue";
                        case "Annulé"   -> "badge-annule";
                        default         -> "badge-planifie";
                    };
                    badge.setText(statut);
                    badge.getStyleClass().setAll("badge", css);
                    setGraphic(badge);
                }
            }
        });

        colReplacementOrReason.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                if (empty || text == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(text);
                    AppointmentRow row = getTableRow() != null ? getTableRow().getItem() : null;
                    if (row != null && row.isConflict()) {
                        setStyle("-fx-text-fill: #dc2626; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #059669; -fx-font-weight: 600;");
                    }
                }
            }
        });

        appointmentsTable.setItems(tableData);
        appointmentsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            boolean hasSelection = newV != null;
            btnEditSelected.setDisable(!hasSelection);
        });
    }

    public void setDoctor(Medecin doctor) {
        this.doctorToDelete = doctor;
        refreshPlan();
    }

    public boolean isCompleted() {
        return completed;
    }

    private void refreshPlan() {
        if (doctorToDelete == null) return;
        btnConfirm.setDisable(true);
        Task<ReassignmentPlan> task = new Task<>() {
            @Override
            protected ReassignmentPlan call() throws SQLException {
                return reassignmentService.calculateReassignment(doctorToDelete);
            }
        };
        task.setOnSucceeded(event -> {
            currentPlan = task.getValue();
            renderPlanUI();
        });
        task.setOnFailed(event -> {
            btnConfirm.setDisable(true);
            showError("Erreur de base de données",
                    "Impossible de calculer le plan de réassignation : "
                            + task.getException().getMessage());
        });
        start(task, "doctor-reassignment-plan");
    }

    private void renderPlanUI() {
        tableData.clear();
        String docName = "Dr. " + doctorToDelete.getNom() + " " + doctorToDelete.getPrenom();

        if (currentPlan.isFullyReassignable()) {
            // Scenario B: All appointments can be reassigned
            titleLabel.setText("Réassignation automatique des rendez-vous");
            subtitleLabel.setText("Les rendez-vous du " + docName + " seront réassignés avant suppression.");

            statusBanner.setStyle("-fx-background-color: #eff6ff; -fx-border-color: #bfdbfe;");
            statusIconWrapper.setStyle("-fx-background-color: #dbeafe;");
            statusIconText.setText("✓");
            statusIconText.setStyle("-fx-text-fill: #2563eb; -fx-font-size: 18px;");

            bannerTitle.setText("Réassignation possible (" + currentPlan.getTotalAppointmentsCount() + " rendez-vous)");
            bannerMessage.setText("Tous les rendez-vous ont un médecin remplaçant disponible dans la même spécialité ("
                    + doctorToDelete.getSpecialite() + "). Veuillez confirmer pour exécuter la réassignation et supprimer le médecin.");

            btnConfirm.setVisible(true);
            btnConfirm.setDisable(false);
            btnConfirm.setText("Confirmer et supprimer");
            btnCancel.setText("Annuler");
            btnEditSelected.setVisible(false);

            for (ReassignmentItem item : currentPlan.getAssignments()) {
                RendezVous rdv = item.appointment();
                Medecin rep = item.replacementDoctor();
                String targetInfo = "→ Dr. " + rep.getNom() + " " + rep.getPrenom() + " (" + rep.getMatricule() + ")";
                tableData.add(new AppointmentRow(
                        rdv,
                        rdv.getDateHeure().format(DATE_TIME_FMT),
                        rdv.getPatientNom(),
                        rdv.getStatut(),
                        targetInfo,
                        false
                ));
            }
        } else {
            // Scenario C: Some appointments cannot be reassigned
            titleLabel.setText("Conflit de réassignation des rendez-vous");
            subtitleLabel.setText("Des rendez-vous ne peuvent pas être réassignés automatiquement.");

            statusBanner.setStyle("-fx-background-color: #fef2f2; -fx-border-color: #fecaca;");
            statusIconWrapper.setStyle("-fx-background-color: #fee2e2;");
            statusIconText.setText("⚠");
            statusIconText.setStyle("-fx-text-fill: #dc2626; -fx-font-size: 18px;");

            bannerTitle.setText("Aucun médecin disponible (" + currentPlan.getUnassignedAppointments().size() + " conflit(s))");
            bannerMessage.setText("No available doctor with the same specialty can accommodate this appointment. "
                    + "Please reassign the appointment manually.\n"
                    + "Le médecin ne sera pas supprimé tant que tous les rendez-vous ne sont pas réassignés.");

            btnConfirm.setVisible(false);
            btnCancel.setText("Fermer");
            btnEditSelected.setVisible(true);
            btnEditSelected.setDisable(true);

            // Add unassigned appointments first
            for (UnassignedAppointment unassigned : currentPlan.getUnassignedAppointments()) {
                RendezVous rdv = unassigned.appointment();
                tableData.add(new AppointmentRow(
                        rdv,
                        rdv.getDateHeure().format(DATE_TIME_FMT),
                        rdv.getPatientNom(),
                        rdv.getStatut(),
                        "⚠ " + unassigned.reason(),
                        true
                ));
            }

            // Also display candidate assignments for context
            for (ReassignmentItem item : currentPlan.getAssignments()) {
                RendezVous rdv = item.appointment();
                Medecin rep = item.replacementDoctor();
                String targetInfo = "→ Dr. " + rep.getNom() + " " + rep.getPrenom() + " (en attente)";
                tableData.add(new AppointmentRow(
                        rdv,
                        rdv.getDateHeure().format(DATE_TIME_FMT),
                        rdv.getPatientNom(),
                        rdv.getStatut(),
                        targetInfo,
                        false
                ));
            }
        }
    }

    @FXML
    private void onEditSelected() {
        AppointmentRow selected = appointmentsTable.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController ctrl = loader.getController();
            ctrl.setRdv(selected.appointment());

            Stage dialog = new Stage();
            dialog.initOwner(appointmentsTable.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Modifier le rendez-vous");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (ctrl.isSaved()) {
                refreshPlan();
            }
        } catch (IOException e) {
            e.printStackTrace();
            showError("Erreur", "Impossible d'ouvrir l'éditeur de rendez-vous : " + e.getMessage());
        }
    }

    @FXML
    private void onConfirm() {
        if (currentPlan == null || !currentPlan.isFullyReassignable()) {
            return;
        }

        ReassignmentPlan plan = currentPlan;
        btnConfirm.setDisable(true);
        btnConfirm.setText("Réassignation en cours…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                reassignmentService.executeReassignment(plan);
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            completed = true;
            close();
        });
        task.setOnFailed(event -> {
            btnConfirm.setDisable(false);
            btnConfirm.setText("Confirmer et supprimer");
            showError("Erreur d'exécution",
                    "La transaction de réassignation a échoué et a été annulée : "
                            + task.getException().getMessage());
        });
        start(task, "doctor-reassignment-execute");
    }

    @FXML
    private void onCancel() {
        close();
    }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

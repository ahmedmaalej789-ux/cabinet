package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.service.DoctorReassignmentService;
import com.cabinet.cabinet.service.DoctorManagementService;
import com.cabinet.cabinet.service.ReassignmentPlan;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;

public class MedecinsController {
    @FXML private TextField searchField;
    @FXML private TableView<Medecin> table;
    @FXML private TableColumn<Medecin, String> colMatricule, colNom, colPrenom,
            colSpecialite, colTelephone;
    @FXML private TableColumn<Medecin, Void> colActions;

    private final DoctorManagementService doctorService = new DoctorManagementService();
    private final DoctorReassignmentService reassignmentService = new DoctorReassignmentService();
    private final ObservableList<Medecin> data = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        colMatricule.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMatricule()));
        colNom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNom()));
        colPrenom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrenom()));
        colSpecialite.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSpecialite()));
        colTelephone.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTelephone()));

        // Modifier / Supprimer buttons on each row
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button edit = new Button("Modifier");
            private final Button schedule = new Button("Horaires");
            private final Button del = new Button("Supprimer");
            private final HBox box = new HBox(8, edit, schedule, del);
            {
                edit.getStyleClass().add("small-button");
                schedule.getStyleClass().add("small-button");
                del.getStyleClass().add("small-danger-button");
                edit.setOnAction(e -> openDialog(getTableView().getItems().get(getIndex())));
                schedule.setOnAction(e -> openSchedule(getTableView().getItems().get(getIndex())));
                del.setOnAction(e -> delete(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
        table.setPlaceholder(new Label("Aucun médecin trouvé"));
        table.setItems(data);
        searchField.textProperty().addListener((obs, old, val) -> loadData());
        loadData();
    }

    private void loadData() {
        String keyword = searchField.getText();
        Task<java.util.List<Medecin>> task = new Task<>() {
            @Override
            protected java.util.List<Medecin> call() throws SQLException {
                return doctorService.findAll(keyword);
            }
        };
        task.setOnSucceeded(event -> data.setAll(task.getValue()));
        task.setOnFailed(event -> showError("Erreur", "Impossible de charger les médecins : "
                + task.getException().getMessage()));
        start(task, "doctors-load");
    }

    @FXML private void onAjouter() { openDialog(null); }

    // null = add mode, a Medecin = edit mode
    private void openDialog(Medecin m) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("medecin-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            MedecinDialogController ctrl = loader.getController();
            if (m != null) ctrl.setMedecin(m);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(m == null ? "Ajouter un médecin" : "Modifier le médecin");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (ctrl.isSaved()) loadData();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void openSchedule(Medecin doctor) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("doctor-schedule-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            DoctorScheduleDialogController controller = loader.getController();
            controller.setDoctor(doctor);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Horaires du Dr. " + doctor.getNom());
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();
        } catch (IOException e) {
            showError("Erreur", "Impossible d'ouvrir les horaires : " + e.getMessage());
        }
    }

    private void delete(Medecin m) {
        Task<ReassignmentPlan> task = new Task<>() {
            @Override
            protected ReassignmentPlan call() throws SQLException {
                return reassignmentService.calculateReassignment(m);
            }
        };
        task.setOnSucceeded(event -> handleDeletionPlan(m, task.getValue()));
        task.setOnFailed(event -> showError("Erreur lors de la suppression",
                task.getException().getMessage()));
        start(task, "doctor-delete-plan");
    }

    private void handleDeletionPlan(Medecin doctor, ReassignmentPlan plan) {
        if (plan.hasNoAppointments()) {
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Êtes-vous sûr de vouloir supprimer le Dr. " + doctor.getNom() + " "
                            + doctor.getPrenom() + " ?\nCe médecin n'a aucun rendez-vous associé.",
                    ButtonType.YES, ButtonType.NO);
            confirmation.setHeaderText(null);
            confirmation.setTitle("Confirmation de suppression");
            if (confirmation.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                deleteDoctor(doctor);
            }
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("doctor-reassignment-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            DoctorReassignmentDialogController ctrl = loader.getController();
            ctrl.setDoctor(doctor);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Suppression & Réassignation — Dr. "
                    + doctor.getNom() + " " + doctor.getPrenom());
            dialog.setScene(scene);
            dialog.showAndWait();

            // Scenario D: Successful reassignment
            if (ctrl.isCompleted()) {
                showInformation("Suppression et réassignation réussies",
                        "Le Dr. " + doctor.getNom() + " " + doctor.getPrenom()
                                + " a été supprimé et ses rendez-vous ont été réassignés avec succès.");
                loadData();
            }
        } catch (IOException e) {
            showError("Erreur lors de la suppression", e.getMessage());
        }
    }

    private void deleteDoctor(Medecin doctor) {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                doctorService.delete(doctor.getMatricule());
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            showInformation("Suppression effectuée",
                    "Le Dr. " + doctor.getNom() + " " + doctor.getPrenom()
                            + " a été supprimé avec succès.");
            loadData();
        });
        task.setOnFailed(event -> showError(
                "Erreur lors de la suppression", task.getException().getMessage()));
        start(task, "doctor-delete");
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void showInformation(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private void showError(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
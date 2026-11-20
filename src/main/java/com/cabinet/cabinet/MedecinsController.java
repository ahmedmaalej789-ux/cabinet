package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.service.DoctorReassignmentService;
import com.cabinet.cabinet.service.ReassignmentPlan;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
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

    private final MedecinDAO dao = new MedecinDAO();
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
        try {
            String k = searchField.getText().trim();
            data.setAll(k.isEmpty() ? dao.findAll() : dao.search(k));
        } catch (SQLException e) {
            e.printStackTrace();
        }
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
        try {
            ReassignmentPlan plan = reassignmentService.calculateReassignment(m);

            // Scenario A: Doctor has no appointments
            if (plan.hasNoAppointments()) {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                        "Êtes-vous sûr de vouloir supprimer le Dr. " + m.getNom() + " " + m.getPrenom()
                                + " ?\nCe médecin n'a aucun rendez-vous associé.",
                        ButtonType.YES, ButtonType.NO);
                a.setHeaderText(null);
                a.setTitle("Confirmation de suppression");
                if (a.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                    dao.delete(m.getMatricule());
                    showInformation("Suppression effectuée",
                            "Le Dr. " + m.getNom() + " " + m.getPrenom() + " a été supprimé avec succès.");
                    loadData();
                }
                return;
            }

            // Scenario B & C: Doctor has appointments -> open Reassignment Dialog
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("doctor-reassignment-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            DoctorReassignmentDialogController ctrl = loader.getController();
            ctrl.setDoctor(m);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Suppression & Réassignation — Dr. " + m.getNom() + " " + m.getPrenom());
            dialog.setScene(scene);
            dialog.showAndWait();

            // Scenario D: Successful reassignment
            if (ctrl.isCompleted()) {
                showInformation("Suppression et réassignation réussies",
                        "Le Dr. " + m.getNom() + " " + m.getPrenom()
                                + " a été supprimé et ses rendez-vous ont été réassignés avec succès.");
                loadData();
            }
        } catch (SQLException | IOException e) {
            e.printStackTrace();
            showError("Erreur lors de la suppression", e.getMessage());
        }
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
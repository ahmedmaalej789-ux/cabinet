package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.service.PatientManagementService;
import com.cabinet.cabinet.service.UserSession;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;

public class PatientsController {
    @FXML private TextField searchField;
    @FXML private TableView<Patient> table;
    @FXML private TableColumn<Patient, String> colTelephone, colNom, colPrenom, colNaissance;
    @FXML private TableColumn<Patient, Void> colActions;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final PatientManagementService patientService = new PatientManagementService();
    private final ObservableList<Patient> data = FXCollections.observableArrayList();
    private java.util.function.Consumer<String> openMedicalRecord = ignored -> {};

    void setMedicalRecordCallback(java.util.function.Consumer<String> callback) {
        openMedicalRecord = callback;
    }

    @FXML
    private void initialize() {
        colTelephone.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTelephone()));
        colNom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNom()));
        colPrenom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrenom()));
        colNaissance.setCellValueFactory(c ->
                new SimpleStringProperty(FMT.format(c.getValue().getDateNaissance())));

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button edit = new Button("Modifier");
            private final Button history = new Button("Historique");
            private final Button record = new Button("Dossier");
            private final Button del = new Button("Supprimer");
            private final HBox box = new HBox(8, edit, history, record, del);
            {
                edit.getStyleClass().add("small-button");
                history.getStyleClass().add("small-button");
                record.getStyleClass().add("small-button");
                del.getStyleClass().add("small-danger-button");
                edit.setOnAction(e -> openDialog(getTableView().getItems().get(getIndex())));
                history.setOnAction(e -> openHistory(getTableView().getItems().get(getIndex())));
                record.setOnAction(e -> openMedicalRecord.accept(
                        getTableView().getItems().get(getIndex()).getTelephone()));
                del.setOnAction(e -> delete(getTableView().getItems().get(getIndex())));
                record.setVisible(UserSession.getInstance().isAdmin());
                record.setManaged(UserSession.getInstance().isAdmin());
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        table.setPlaceholder(new Label("Aucun patient trouvé"));
        table.setItems(data);
        searchField.textProperty().addListener((obs, old, val) -> loadData());
        loadData();
    }

    private void loadData() {
        String keyword = searchField.getText() == null
                ? "" : searchField.getText().trim();
        Task<java.util.List<Patient>> task = new Task<>() {
            @Override
            protected java.util.List<Patient> call() throws SQLException {
                return patientService.search(keyword);
            }
        };
        task.setOnSucceeded(event -> data.setAll(task.getValue()));
        task.setOnFailed(event -> showError("Chargement des patients impossible : "
                + task.getException().getMessage()));
        start(task, "patients-load");
    }

    @FXML private void onAjouter() { openDialog(null); }

    private void openDialog(Patient p) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("patient-dialog.fxml"));
            if (loader.getLocation() == null) {
                throw new IOException("Resource patient-dialog.fxml introuvable.");
            }
            Scene scene = new Scene(loader.load());
            PatientDialogController ctrl = loader.getController();
            if (p != null) ctrl.setPatient(p);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(p == null ? "Ajouter un patient" : "Modifier le patient");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (ctrl.isSaved()) loadData();
        } catch (IOException e) {
            e.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Impossible d'ouvrir le formulaire patient : " + e.getMessage(),
                    ButtonType.OK);
            alert.setHeaderText(null);
            alert.showAndWait();
        }
    }

    private void openHistory(Patient patient) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("patient-history-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            PatientHistoryDialogController controller = loader.getController();
            controller.setPatient(patient);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Historique — " + patient.getNom() + " " + patient.getPrenom());
            dialog.setScene(scene);
            dialog.showAndWait();
        } catch (IOException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Impossible d'ouvrir l'historique : " + e.getMessage(),
                    ButtonType.OK);
            alert.setHeaderText(null);
            alert.showAndWait();
        }
    }

    private void delete(Patient p) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer " + p.getNom() + " " + p.getPrenom()
                        + " ?\nSes rendez-vous seront aussi supprimés.",
                ButtonType.YES, ButtonType.NO);
        a.setHeaderText(null);
        if (a.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                patientService.delete(p.getTelephone());
                return null;
            }
        };
        task.setOnSucceeded(event -> loadData());
        task.setOnFailed(event -> showError(
                "Suppression ou journalisation impossible : "
                        + task.getException().getMessage()));
        start(task, "patient-delete");
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Erreur patient");
        alert.showAndWait();
    }
}
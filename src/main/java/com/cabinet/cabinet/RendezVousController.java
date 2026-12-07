package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.ExportService;
import com.cabinet.cabinet.service.NotificationService;
import com.cabinet.cabinet.service.AppointmentManagementService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class RendezVousController {
    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterBox;
    @FXML private TableView<RendezVous> table;
    @FXML private TableColumn<RendezVous, String> colDate, colHeure, colMedecin, colSpecialite,
            colPatient, colTelephone, colStatut;
    @FXML private TableColumn<RendezVous, Void> colActions;

    private static final String ALL = "Tous les statuts";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final RendezVousDAO dao = new RendezVousDAO();
    private final AppointmentManagementService appointmentService =
            new AppointmentManagementService();
    private final ExportService exportService = new ExportService();
    private final NotificationService notificationService = new NotificationService();
    private final ObservableList<RendezVous> data = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        filterBox.setItems(FXCollections.observableArrayList(ALL, "Planifié", "Effectué", "Annulé"));
        filterBox.setValue(ALL);

        colDate.setCellValueFactory(c -> new SimpleStringProperty(DATE_FMT.format(c.getValue().getDateHeure())));
        colHeure.setCellValueFactory(c -> new SimpleStringProperty(TIME_FMT.format(c.getValue().getDateHeure())));
        colMedecin.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMedecinNom()));
        colSpecialite.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSpecialite()));
        colPatient.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPatientNom()));
        colTelephone.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTelephonePatient()));
        colStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatut()));

        colStatut.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                if (empty || statut == null) {
                    setGraphic(null);
                    return;
                }
                String css = switch (statut) {
                    case "Effectué" -> "badge-effectue";
                    case "Annulé" -> "badge-annule";
                    default -> "badge-planifie";
                };
                badge.setText(statut);
                badge.getStyleClass().setAll("badge", css);
                setGraphic(badge);
            }
        });

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button edit = new Button("Modifier");
            private final Button slip = new Button("Fiche PDF");
            private final Button del = new Button("Annuler");
            private final HBox box = new HBox(6, edit, slip, del);
            {
                edit.getStyleClass().add("small-button");
                slip.getStyleClass().add("small-button");
                del.getStyleClass().add("small-danger-button");
                edit.setOnAction(e -> openDialog(getTableView().getItems().get(getIndex())));
                slip.setOnAction(e -> exportSlip(getTableView().getItems().get(getIndex())));
                del.setOnAction(e -> delete(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        table.setPlaceholder(new Label("Aucun rendez-vous trouvé"));
        table.setItems(data);

        searchField.textProperty().addListener((obs, o, n) -> loadData());
        filterBox.valueProperty().addListener((obs, o, n) -> loadData());
        loadData();
    }

    private void loadData() {
        String status = ALL.equals(filterBox.getValue()) ? null : filterBox.getValue();
        String keyword = searchField.getText() == null ? "" : searchField.getText().trim();
        Task<List<RendezVous>> task = new Task<>() {
            @Override
            protected List<RendezVous> call() throws SQLException {
                return dao.find(status, keyword);
            }
        };
        task.setOnSucceeded(event -> data.setAll(task.getValue()));
        task.setOnFailed(event -> showAlert(Alert.AlertType.ERROR,
                "Erreur de base de données : " + task.getException().getMessage()));
        start(task, "appointments-load");
    }

    @FXML private void onAjouter() { openDialog(null); }

    private void openDialog(RendezVous r) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController ctrl = loader.getController();
            if (r != null) ctrl.setRdv(r);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(r == null ? "Nouveau rendez-vous" : "Modifier le rendez-vous");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (ctrl.isSaved()) loadData();
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Impossible d'ouvrir la fenêtre : " + e.getMessage());
        }
    }

    private void delete(RendezVous r) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Annuler le rendez-vous de " + r.getPatientNom() + " le "
                        + DATE_FMT.format(r.getDateHeure()) + " ?", ButtonType.YES, ButtonType.NO);
        a.setHeaderText(null);
        if (a.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() throws SQLException {
                appointmentService.cancel(r.getId());
                try {
                    notificationService.appointmentCancelled(r.getId());
                    return false;
                } catch (SQLException notificationFailure) {
                    return true;
                }
            }
        };
        task.setOnSucceeded(event -> {
            loadData();
            if (task.getValue()) {
                showAlert(Alert.AlertType.WARNING,
                        "Le rendez-vous est annulé, mais la notification n'a pas pu être créée.");
            }
        });
        task.setOnFailed(event -> showAlert(Alert.AlertType.ERROR,
                "Annulation ou notification impossible : "
                        + task.getException().getMessage()));
        start(task, "appointment-cancel");
    }

    // ===== EXPORTS =====

    @FXML
    private void onExportCsv() {
        List<RendezVous> list = new ArrayList<>(data);
        if (list.isEmpty()) {
            showAlert(Alert.AlertType.INFORMATION, "Aucun rendez-vous à exporter.");
            return;
        }
        File file = chooseFile("Exporter en CSV", "rendez-vous_" + stamp() + ".csv", "Fichier CSV", "*.csv");
        if (file == null) return;
        try {
            exportService.exportAppointmentsToCsv(list, file);
            showAlert(Alert.AlertType.INFORMATION, "Export terminé (" + list.size() + " lignes) :\n" + file.getAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Export impossible : " + e.getMessage());
        }
    }

    @FXML
    private void onExportPdf() {
        List<RendezVous> list = new ArrayList<>(data);
        if (list.isEmpty()) {
            showAlert(Alert.AlertType.INFORMATION, "Aucun rendez-vous à exporter.");
            return;
        }
        File file = chooseFile("Exporter le rapport PDF", "rapport-rendez-vous_" + stamp() + ".pdf", "Document PDF", "*.pdf");
        if (file == null) return;
        try {
            exportService.exportAppointmentsReportPdf(list, filterDescription(), file);
            showAlert(Alert.AlertType.INFORMATION, "Rapport généré (" + list.size() + " rendez-vous) :\n" + file.getAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Export impossible : " + e.getMessage());
        }
    }

    private void exportSlip(RendezVous r) {
        File file = chooseFile("Enregistrer la fiche de rendez-vous", "fiche-rdv_" + r.getId() + ".pdf", "Document PDF", "*.pdf");
        if (file == null) return;
        try {
            Patient patient = new PatientDAO().findAll().stream()
                    .filter(p -> p.getTelephone().equals(r.getTelephonePatient()))
                    .findFirst().orElse(null);
            exportService.exportPatientAppointmentSlipPdf(r, patient, file);
            showAlert(Alert.AlertType.INFORMATION, "Fiche générée :\n" + file.getAbsolutePath());
        } catch (SQLException | IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Export impossible : " + e.getMessage());
        }
    }

    private String filterDescription() {
        List<String> parts = new ArrayList<>();
        if (!ALL.equals(filterBox.getValue())) parts.add("Statut : " + filterBox.getValue());
        String k = searchField.getText() == null ? "" : searchField.getText().trim();
        if (!k.isEmpty()) parts.add("Recherche : " + k);
        return parts.isEmpty() ? "Tous les rendez-vous" : String.join(" | ", parts);
    }

    private File chooseFile(String title, String initialName, String description, String extension) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.setInitialFileName(initialName);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(description, extension));
        return fc.showSaveDialog(table.getScene().getWindow());
    }

    private String stamp() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
    }

    private void showAlert(Alert.AlertType type, String message) {
        Alert a = new Alert(type, message, ButtonType.OK);
        a.setHeaderText(null);
        a.showAndWait();
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }
}
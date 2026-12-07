package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.Prescription;
import com.cabinet.cabinet.model.PrescriptionItem;
import com.cabinet.cabinet.service.ExportService;
import com.cabinet.cabinet.service.MedicalRecordService;
import com.cabinet.cabinet.service.PrescriptionService;
import com.cabinet.cabinet.service.UserSession;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PrescriptionsController {
    private static final Logger LOGGER =
            Logger.getLogger(PrescriptionsController.class.getName());
    @FXML private ComboBox<Patient> patientBox;
    @FXML private Label statusLabel;
    @FXML private TableView<Prescription> prescriptionTable;
    @FXML private TableColumn<Prescription, String> referenceColumn, dateColumn,
            doctorColumn, statusColumn;
    @FXML private TextArea detailsArea;
    @FXML private Button issueButton, amendButton, cancelButton, exportButton;

    private final MedicalRecordService medicalService = new MedicalRecordService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final ExportService exportService = new ExportService();
    private String initialPatientTelephone;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    private void initialize() {
        patientBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Patient patient) {
                return patient == null ? "" : patient.getNom() + " " + patient.getPrenom()
                        + " · " + patient.getTelephone();
            }
            @Override public Patient fromString(String value) { return null; }
        });
        referenceColumn.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().reference()));
        dateColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().issuedAt().format(DATE_FORMAT)));
        doctorColumn.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().doctorName()));
        statusColumn.setCellValueFactory(cell ->
                new SimpleStringProperty(statusText(cell.getValue().status())));
        prescriptionTable.setPlaceholder(new Label("Aucune ordonnance pour ce patient."));
        prescriptionTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, prescription) -> renderDetails(prescription));
        boolean doctor = UserSession.getInstance().isDoctor();
        issueButton.setDisable(!doctor);
        amendButton.setDisable(!doctor);
        cancelButton.setDisable(!doctor);
        patientBox.valueProperty().addListener((observable, oldPatient, patient) -> {
            if (patient != null) loadPrescriptions(patient);
        });
        loadPatients();
    }

    @FXML
    private void onIssue() {
        Patient patient = patientBox.getValue();
        if (patient != null) openPrescriptionDialog(patient, null);
    }

    @FXML
    private void onAmend() {
        Prescription selected = prescriptionTable.getSelectionModel().getSelectedItem();
        Patient patient = patientBox.getValue();
        if (selected == null || patient == null) {
            showError("Sélectionnez une ordonnance à amender.");
            return;
        }
        if (!"ISSUED".equals(selected.status())) {
            showError("Seule une ordonnance en cours peut être amendée.");
            return;
        }
        openPrescriptionDialog(patient, selected);
    }

    @FXML
    private void onCancel() {
        Prescription selected = prescriptionTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Sélectionnez une ordonnance à annuler.");
            return;
        }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Annuler l'ordonnance " + selected.reference() + " ?",
                ButtonType.YES, ButtonType.NO);
        confirmation.setHeaderText("Confirmer l'annulation");
        if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                prescriptionService.cancel(selected.id());
                return null;
            }
        };
        task.setOnSucceeded(event -> loadPrescriptions(patientBox.getValue()));
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "prescription-cancel");
    }

    @FXML
    private void onExportPdf() {
        Prescription prescription = prescriptionTable.getSelectionModel().getSelectedItem();
        Patient patient = patientBox.getValue();
        if (prescription == null || patient == null) {
            showError("Sélectionnez une ordonnance à imprimer.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Enregistrer l'ordonnance");
        chooser.setInitialFileName(prescription.reference() + ".pdf");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Document PDF", "*.pdf"));
        File file = chooser.showSaveDialog(exportButton.getScene().getWindow());
        if (file == null) return;
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                exportService.exportPrescriptionPdf(prescription, patient, file);
                prescriptionService.recordExport(prescription);
                return null;
            }
        };
        task.setOnSucceeded(event -> statusLabel.setText("PDF enregistré : " + file.getName()));
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "prescription-pdf-export");
    }

    private void loadPatients() {
        Task<List<Patient>> task = new Task<>() {
            @Override
            protected List<Patient> call() throws SQLException {
                return medicalService.findAccessiblePatients();
            }
        };
        task.setOnSucceeded(event -> {
            patientBox.setItems(FXCollections.observableArrayList(task.getValue()));
            Patient initial = initialPatientTelephone == null ? null
                    : task.getValue().stream()
                            .filter(patient -> initialPatientTelephone.equals(
                                    patient.getTelephone()))
                            .findFirst().orElse(null);
            if (initial != null) patientBox.setValue(initial);
            else if (!task.getValue().isEmpty()) patientBox.setValue(task.getValue().get(0));
            else statusLabel.setText("Aucun patient accessible");
        });
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "prescription-patients-load");
    }

    void setInitialPatientTelephone(String telephone) {
        initialPatientTelephone = telephone;
        if (telephone != null) {
            patientBox.getItems().stream()
                    .filter(patient -> telephone.equals(patient.getTelephone()))
                    .findFirst().ifPresent(patientBox::setValue);
        }
    }

    private void loadPrescriptions(Patient patient) {
        statusLabel.setText("Chargement de l'historique…");
        Task<List<Prescription>> task = new Task<>() {
            @Override
            protected List<Prescription> call() throws SQLException {
                return prescriptionService.findByPatient(patient.getTelephone());
            }
        };
        task.setOnSucceeded(event -> {
            prescriptionTable.setItems(FXCollections.observableArrayList(task.getValue()));
            statusLabel.setText(task.getValue().size() + " ordonnance(s)");
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Chargement impossible");
            showError(message(task.getException()));
        });
        start(task, "prescription-history-load");
    }

    private void renderDetails(Prescription prescription) {
        if (prescription == null) {
            detailsArea.clear();
            return;
        }
        StringBuilder text = new StringBuilder("Référence : ")
                .append(prescription.reference()).append('\n')
                .append("Consultation : ")
                .append(prescription.consultationDate().format(DATE_FORMAT)).append('\n')
                .append("Statut : ").append(statusText(prescription.status())).append("\n\n");
        for (PrescriptionItem item : prescription.items()) {
            text.append("• ").append(item.medicationName()).append(" — ")
                    .append(item.dosage()).append(" — ").append(item.frequency())
                    .append(" — ").append(item.duration()).append(" — ")
                    .append(item.route());
            if (item.instructions() != null && !item.instructions().isBlank()) {
                text.append(" — ").append(item.instructions());
            }
            text.append('\n');
        }
        if (prescription.generalInstructions() != null
                && !prescription.generalInstructions().isBlank()) {
            text.append("\nInstructions : ")
                    .append(prescription.generalInstructions());
        }
        detailsArea.setText(text.toString());
    }

    private void openPrescriptionDialog(Patient patient, Prescription source) {
        URL fxmlLocation = HelloApplication.class.getResource("prescription-dialog.fxml");
        try {
            if (fxmlLocation == null) {
                throw new IOException(
                        "Ressource prescription-dialog.fxml introuvable sur le classpath.");
            }
            FXMLLoader loader = new FXMLLoader(fxmlLocation);
            Scene scene = new Scene(loader.load());
            PrescriptionDialogController controller = loader.getController();
            controller.setPatient(patient, source);
            Stage stage = new Stage();
            stage.initOwner(issueButton.getScene().getWindow());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(source == null ? "Nouvelle ordonnance" : "Amender l'ordonnance");
            stage.setResizable(false);
            stage.setScene(scene);
            stage.showAndWait();
            if (controller.isSaved()) loadPrescriptions(patient);
        } catch (IOException | RuntimeException exception) {
            LOGGER.log(Level.SEVERE,
                    "Échec du chargement de la fenêtre d'ordonnance. FXML : "
                            + (fxmlLocation == null ? "introuvable" : fxmlLocation),
                    exception);
            Throwable rootCause = rootCause(exception);
            String detail = rootCause.getMessage() == null
                    ? rootCause.getClass().getSimpleName()
                    : rootCause.getClass().getSimpleName() + " : " + rootCause.getMessage();
            showError("Impossible d'ouvrir le formulaire d'ordonnance.\n"
                    + "Détail : " + detail + "\n"
                    + "Ressource : "
                    + (fxmlLocation == null ? "introuvable" : fxmlLocation.toExternalForm()));
        }
    }

    private Throwable rootCause(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private String statusText(String status) {
        return switch (status) {
            case "ISSUED" -> "En cours";
            case "AMENDED" -> "Amendée";
            case "CANCELLED" -> "Annulée";
            default -> status;
        };
    }

    private String message(Throwable error) {
        return error == null || error.getMessage() == null
                ? "Une erreur inattendue s'est produite." : error.getMessage();
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Ordonnances");
        alert.showAndWait();
    }
}

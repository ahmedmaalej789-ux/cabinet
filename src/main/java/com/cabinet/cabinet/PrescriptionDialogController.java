package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.Prescription;
import com.cabinet.cabinet.model.PrescriptionItem;
import com.cabinet.cabinet.service.MedicalRecordService;
import com.cabinet.cabinet.service.PrescriptionService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class PrescriptionDialogController {
    @FXML private Label patientLabel, titleLabel, statusLabel;
    @FXML private ComboBox<Consultation> consultationBox;
    @FXML private TextField medicationField, dosageField, frequencyField,
            durationField, routeField, itemInstructionsField;
    @FXML private TextArea generalInstructionsField;
    @FXML private ListView<String> itemsList;

    private final MedicalRecordService medicalService = new MedicalRecordService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final ObservableList<PrescriptionItem> items =
            FXCollections.observableArrayList();
    private Patient patient;
    private Prescription source;
    private boolean saved;

    @FXML
    private void initialize() {
        itemsList.setItems(FXCollections.observableArrayList());
        consultationBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Consultation consultation) {
                return consultation == null ? "" : consultation.consultationDate()
                        + " · Dr. " + consultation.doctorName()
                        + " · " + consultation.specialty();
            }
            @Override public Consultation fromString(String value) { return null; }
        });
    }

    public void setPatient(Patient patient, Prescription source) {
        this.patient = patient;
        this.source = source;
        patientLabel.setText(patient.getNom() + " " + patient.getPrenom()
                + " · " + patient.getTelephone());
        if (source != null) {
            titleLabel.setText("Nouvelle version — " + source.reference());
            generalInstructionsField.setText(source.generalInstructions());
            consultationBox.setDisable(true);
            items.addAll(source.items());
            refreshItems();
        } else {
            titleLabel.setText("Nouvelle ordonnance");
        }
        loadConsultations();
    }

    public boolean isSaved() { return saved; }

    @FXML
    private void onAddItem() {
        PrescriptionItem item = new PrescriptionItem(
                medicationField.getText().trim(), dosageField.getText().trim(),
                frequencyField.getText().trim(), durationField.getText().trim(),
                routeField.getText().trim(), itemInstructionsField.getText().trim());
        try {
            validateForDisplay(item);
            items.add(item);
            refreshItems();
            medicationField.clear();
            dosageField.clear();
            frequencyField.clear();
            durationField.clear();
            routeField.clear();
            itemInstructionsField.clear();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    @FXML
    private void onRemoveItem() {
        int selected = itemsList.getSelectionModel().getSelectedIndex();
        if (selected >= 0) {
            items.remove(selected);
            refreshItems();
        }
    }

    @FXML
    private void onSave() {
        if (items.isEmpty()) {
            showError("Ajoutez au moins un médicament.");
            return;
        }
        Consultation consultation = consultationBox.getValue();
        if (source == null && consultation == null) {
            showError("Sélectionnez la consultation associée.");
            return;
        }
        List<PrescriptionItem> snapshot = List.copyOf(items);
        String instructions = generalInstructionsField.getText();
        Task<Long> task = new Task<>() {
            @Override
            protected Long call() throws SQLException {
                return source == null
                        ? prescriptionService.issue(consultation.id(), snapshot, instructions)
                        : prescriptionService.amend(source.id(), snapshot, instructions);
            }
        };
        statusLabel.setText("Enregistrement sécurisé…");
        task.setOnSucceeded(event -> {
            saved = true;
            close();
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Enregistrement impossible");
            showError(message(task.getException()));
        });
        start(task);
    }

    @FXML private void onClose() { close(); }

    private void loadConsultations() {
        if (patient == null) return;
        Task<List<Consultation>> task = new Task<>() {
            @Override
            protected List<Consultation> call() throws SQLException {
                return medicalService.findConsultations(patient.getTelephone(), null, LocalDate.now());
            }
        };
        task.setOnSucceeded(event -> {
            List<Consultation> choices = source == null
                    ? task.getValue()
                    : task.getValue().stream()
                            .filter(consultation ->
                                    consultation.id() == source.consultationId()).toList();
            consultationBox.setItems(FXCollections.observableArrayList(choices));
            if (source != null && !choices.isEmpty()) {
                consultationBox.setValue(choices.get(0));
            }
        });
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task);
    }

    private void validateForDisplay(PrescriptionItem item) {
        if (item.medicationName().isBlank() || item.dosage().isBlank()
                || item.frequency().isBlank() || item.duration().isBlank()
                || item.route().isBlank()) {
            throw new IllegalArgumentException(
                    "Renseignez le médicament, dosage, fréquence, durée et voie.");
        }
        if (item.medicationName().length() > 200 || item.dosage().length() > 120
                || item.frequency().length() > 200 || item.duration().length() > 120
                || item.route().length() > 100) {
            throw new IllegalArgumentException("Un champ dépasse la longueur autorisée.");
        }
    }

    private void refreshItems() {
        itemsList.setItems(FXCollections.observableArrayList(items.stream()
                .map(item -> item.medicationName() + " · " + item.dosage()
                        + " · " + item.frequency() + " · " + item.duration()
                        + " · " + item.route()).toList()));
    }

    private void start(Task<?> task) {
        Thread thread = new Thread(task, "prescription-dialog-task");
        thread.setDaemon(true);
        thread.start();
    }

    private String message(Throwable error) {
        return error == null || error.getMessage() == null
                ? "Une erreur inattendue s'est produite." : error.getMessage();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Ordonnance");
        alert.showAndWait();
    }

    private void close() {
        ((Stage) patientLabel.getScene().getWindow()).close();
    }
}

package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.MedicalProfile;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.service.MedicalRecordService;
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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class MedicalRecordsController {
    @FXML private ComboBox<Patient> patientBox;
    @FXML private ComboBox<Medecin> doctorFilter;
    @FXML private Label patientDetailsLabel, statusLabel;
    @FXML private TextArea allergiesField, chronicField, medicalHistoryField, observationsField;
    @FXML private ComboBox<String> bloodGroupBox;
    @FXML private DatePicker fromDate, toDate;
    @FXML private TableView<Consultation> consultationTable;
    @FXML private TableColumn<Consultation, String> dateColumn, doctorColumn,
            specialtyColumn, diagnosisColumn;
    @FXML private Button saveProfileButton, addConsultationButton;
    @FXML private VBox content;

    private final MedicalRecordService service = new MedicalRecordService();
    private String initialPatientTelephone;
    private java.util.function.Consumer<String> openPrescriptions = ignored -> {};
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    private void initialize() {
        bloodGroupBox.setItems(FXCollections.observableArrayList(
                "", "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"));
        patientBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Patient patient) {
                return patient == null ? "" : patient.getNom() + " " + patient.getPrenom()
                        + " · " + patient.getTelephone();
            }

            @Override
            public Patient fromString(String value) { return null; }
        });
        doctorFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Medecin doctor) {
                return doctor == null ? "Tous les médecins"
                        : doctor.getNom() + " " + doctor.getPrenom()
                        + " · " + doctor.getSpecialite();
            }
            @Override public Medecin fromString(String value) { return null; }
        });
        dateColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().consultationDate().format(DATE_FORMAT)));
        doctorColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().doctorName()));
        specialtyColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().specialty()));
        diagnosisColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().diagnosis()));
        consultationTable.setPlaceholder(new Label("Aucune consultation enregistrée."));
        patientBox.valueProperty().addListener((observable, oldPatient, patient) -> {
            if (patient != null) loadPatient(patient);
        });
        loadPatients();
        loadDoctors();
    }

    @FXML
    private void onRefresh() {
        if (patientBox.getValue() == null) loadPatients();
        else loadPatient(patientBox.getValue());
    }

    @FXML
    private void onApplyDateFilter() {
        Patient patient = patientBox.getValue();
        if (patient == null) return;
        if (fromDate.getValue() != null && toDate.getValue() != null
                && fromDate.getValue().isAfter(toDate.getValue())) {
            showError("La date de début ne peut pas dépasser la date de fin.");
            return;
        }
        loadConsultations(patient);
    }

    @FXML
    private void onSaveProfile() {
        Patient patient = patientBox.getValue();
        if (patient == null) return;
        MedicalProfile profile = new MedicalProfile(patient.getTelephone(),
                bloodGroupBox.getValue(), allergiesField.getText(), chronicField.getText(),
                medicalHistoryField.getText(), observationsField.getText());
        statusLabel.setText("Enregistrement du dossier…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                service.saveProfile(profile);
                return null;
            }
        };
        task.setOnSucceeded(event -> statusLabel.setText("Dossier enregistré"));
        task.setOnFailed(event -> {
            statusLabel.setText("Enregistrement impossible");
            showError(message(task.getException()));
        });
        start(task, "medical-profile-save");
    }

    @FXML
    private void onAddConsultation() {
        Patient patient = patientBox.getValue();
        if (patient == null) return;
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("consultation-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            ConsultationDialogController controller = loader.getController();
            controller.setPatient(patient, null);
            Stage stage = new Stage();
            stage.initOwner(content.getScene().getWindow());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Nouvelle consultation");
            stage.setScene(scene);
            stage.setResizable(false);
            stage.showAndWait();
            if (controller.isSaved()) loadConsultations(patient);
        } catch (IOException exception) {
            showError("Impossible d'ouvrir la consultation : " + exception.getMessage());
        }
    }

    @FXML
    private void onEditConsultation() {
        Patient patient = patientBox.getValue();
        Consultation consultation =
                consultationTable.getSelectionModel().getSelectedItem();
        if (patient == null || consultation == null) {
            showError("Sélectionnez une consultation à ouvrir.");
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("consultation-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            ConsultationDialogController controller = loader.getController();
            controller.setPatient(patient, consultation);
            Stage stage = new Stage();
            stage.initOwner(content.getScene().getWindow());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Détail de la consultation");
            stage.setScene(scene);
            stage.setResizable(false);
            stage.showAndWait();
            if (controller.isSaved()) loadConsultations(patient);
        } catch (IOException exception) {
            showError("Impossible d'ouvrir la consultation : " + exception.getMessage());
        }
    }

    private void loadPatients() {
        statusLabel.setText("Chargement des patients…");
        Task<List<Patient>> task = new Task<>() {
            @Override
            protected List<Patient> call() throws SQLException {
                return service.findAccessiblePatients();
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
            else {
                patientDetailsLabel.setText("Aucun patient accessible.");
                clearProfile();
                consultationTable.getItems().clear();
                statusLabel.setText("Aucun patient");
            }
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Chargement impossible");
            showError(message(task.getException()));
        });
        start(task, "medical-patients-load");
    }

    public void setInitialPatientTelephone(String telephone) {
        initialPatientTelephone = telephone;
        if (telephone != null) {
            patientBox.getItems().stream()
                    .filter(patient -> telephone.equals(patient.getTelephone()))
                    .findFirst().ifPresent(patientBox::setValue);
        }
    }

    void setPrescriptionsCallback(java.util.function.Consumer<String> callback) {
        openPrescriptions = callback;
    }

    @FXML
    private void onOpenPrescriptions() {
        Patient patient = patientBox.getValue();
        if (patient != null) openPrescriptions.accept(patient.getTelephone());
    }

    private void loadPatient(Patient patient) {
        patientDetailsLabel.setText(patient.getNom() + " " + patient.getPrenom()
                + " · " + patient.getTelephone() + " · Né(e) le "
                + patient.getDateNaissance());
        statusLabel.setText("Chargement du dossier…");
        Task<MedicalProfile> profileTask = new Task<>() {
            @Override
            protected MedicalProfile call() throws SQLException {
                return service.getProfile(patient.getTelephone());
            }
        };
        profileTask.setOnSucceeded(event -> {
            renderProfile(profileTask.getValue());
            statusLabel.setText("Dossier chargé");
        });
        profileTask.setOnFailed(event -> {
            statusLabel.setText("Chargement impossible");
            showError(message(profileTask.getException()));
        });
        start(profileTask, "medical-profile-load");
        loadConsultations(patient);
    }

    private void loadConsultations(Patient patient) {
        Medecin selectedDoctor = doctorFilter.getValue();
        String doctorId = selectedDoctor == null ? null : selectedDoctor.getMatricule();
        Task<List<Consultation>> task = new Task<>() {
            @Override
            protected List<Consultation> call() throws SQLException {
                return service.findConsultations(patient.getTelephone(), doctorId,
                        fromDate.getValue(), toDate.getValue());
            }
        };
        task.setOnSucceeded(event ->
                consultationTable.setItems(FXCollections.observableArrayList(task.getValue())));
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "medical-consultations-load");
    }

    private void loadDoctors() {
        Task<List<Medecin>> task = new Task<>() {
            @Override
            protected List<Medecin> call() throws SQLException {
                return service.findAccessibleDoctors();
            }
        };
        task.setOnSucceeded(event -> {
            doctorFilter.getItems().setAll(task.getValue());
            if (task.getValue().size() == 1) doctorFilter.setValue(task.getValue().get(0));
        });
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "medical-doctor-filter-load");
    }

    private void renderProfile(MedicalProfile profile) {
        bloodGroupBox.setValue(profile.bloodGroup() == null ? "" : profile.bloodGroup());
        allergiesField.setText(profile.knownAllergies());
        chronicField.setText(profile.chronicDiseases());
        medicalHistoryField.setText(profile.medicalHistory());
        observationsField.setText(profile.clinicalObservations());
    }

    private void clearProfile() {
        bloodGroupBox.setValue("");
        allergiesField.clear();
        chronicField.clear();
        medicalHistoryField.clear();
        observationsField.clear();
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private String message(Throwable error) {
        return error == null || error.getMessage() == null
                ? "Une erreur inattendue s'est produite." : error.getMessage();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Dossier médical");
        alert.showAndWait();
    }
}

package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.PatientHistoryService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class PatientHistoryDialogController {
    @FXML private Label patientLabel, patientMetaLabel, patientInitialLabel,
            messageLabel, totalCountLabel, upcomingCountLabel, pastCountLabel,
            nextAppointmentLabel;
    @FXML private DatePicker fromPicker, toPicker;
    @FXML private ComboBox<Medecin> doctorFilter;
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<RendezVous> table;
    @FXML private TableColumn<RendezVous, String> colDate, colTime, colDoctor,
            colSpecialty, colStatus;
    @FXML private TableColumn<RendezVous, Void> colActions;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final PatientHistoryService service = new PatientHistoryService();
    private final ObservableList<RendezVous> data = FXCollections.observableArrayList();
    private Patient patient;

    @FXML
    private void initialize() {
        statusFilter.setItems(FXCollections.observableArrayList(
                "Tous les statuts", "Planifié", "Effectué", "Annulé"));
        statusFilter.setValue("Tous les statuts");

        try {
            doctorFilter.setItems(FXCollections.observableArrayList(
                    new MedecinDAO().findAll()));
        } catch (SQLException e) {
            messageLabel.setText("Impossible de charger les médecins.");
        }
        doctorFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Medecin doctor) {
                if (doctor == null) return "Tous les médecins";
                return "Dr. " + doctor.getNom() + " " + doctor.getPrenom()
                        + " — " + doctor.getSpecialite();
            }
            @Override
            public Medecin fromString(String text) {
                return null;
            }
        });

        colDate.setCellValueFactory(c ->
                new SimpleStringProperty(DATE_FMT.format(c.getValue().getDateHeure())));
        colTime.setCellValueFactory(c ->
                new SimpleStringProperty(TIME_FMT.format(c.getValue().getDateHeure())));
        colDoctor.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getMedecinNom()));
        colSpecialty.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getSpecialite()));
        colStatus.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getStatut()));

        colStatus.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    return;
                }
                String css = switch (status) {
                    case "Effectué" -> "badge-effectue";
                    case "Annulé" -> "badge-annule";
                    default -> "badge-planifie";
                };
                badge.setText(status);
                badge.getStyleClass().setAll("badge", css);
                setGraphic(badge);
            }
        });

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button details = new Button("Détails");
            {
                details.getStyleClass().add("small-button");
                details.setOnAction(e ->
                        openAppointmentDetails(
                                getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : details);
            }
        });

        table.setItems(data);
        table.setPlaceholder(new Label("Aucun rendez-vous trouvé"));

        fromPicker.valueProperty().addListener((obs, oldValue, value) -> refresh());
        toPicker.valueProperty().addListener((obs, oldValue, value) -> refresh());
        doctorFilter.valueProperty().addListener((obs, oldValue, value) -> refresh());
        statusFilter.valueProperty().addListener((obs, oldValue, value) -> refresh());
    }

    public void setPatient(Patient patient) {
        this.patient = patient;
        String fullName = patient.getPrenom() + " " + patient.getNom();
        patientLabel.setText(fullName);
        patientInitialLabel.setText(patient.getPrenom().isBlank()
                ? "?" : patient.getPrenom().substring(0, 1).toUpperCase());
        int age = Period.between(patient.getDateNaissance(), java.time.LocalDate.now()).getYears();
        patientMetaLabel.setText("Patient · " + patient.getTelephone()
                + " · " + DATE_FMT.format(patient.getDateNaissance())
                + " · " + age + " ans");
        refresh();
    }

    public void refresh() {
        if (patient == null) return;
        try {
            String status = statusFilter.getValue();
            if ("Tous les statuts".equals(status)) status = null;
            Medecin doctor = doctorFilter.getValue();
            boolean unfiltered = fromPicker.getValue() == null
                    && toPicker.getValue() == null && doctor == null && status == null;
            List<RendezVous> fullHistory = service.getHistory(
                    patient.getTelephone(), null, null, null, null);
            List<RendezVous> filteredHistory = unfiltered ? fullHistory : service.getHistory(
                    patient.getTelephone(), fromPicker.getValue(), toPicker.getValue(),
                    doctor == null ? null : doctor.getMatricule(), status);
            updateProfileSummary(fullHistory);
            data.setAll(filteredHistory);
            messageLabel.setText("");
        } catch (IllegalArgumentException | SecurityException e) {
            messageLabel.setText(e.getMessage());
        } catch (SQLException e) {
            messageLabel.setText("Erreur de base de données : " + e.getMessage());
        }
    }

    private void updateProfileSummary(List<RendezVous> appointments) {
        LocalDateTime now = LocalDateTime.now();
        List<RendezVous> upcoming = appointments.stream()
                .filter(appointment -> "Planifié".equals(appointment.getStatut()))
                .filter(appointment -> appointment.getDateHeure().isAfter(now))
                .sorted(java.util.Comparator.comparing(RendezVous::getDateHeure))
                .toList();
        long past = appointments.stream()
                .filter(appointment -> appointment.getDateHeure().isBefore(now))
                .count();

        totalCountLabel.setText(Integer.toString(appointments.size()));
        upcomingCountLabel.setText(Integer.toString(upcoming.size()));
        pastCountLabel.setText(Long.toString(past));
        if (upcoming.isEmpty()) {
            nextAppointmentLabel.setText("Aucun rendez-vous à venir");
        } else {
            RendezVous next = upcoming.getFirst();
            nextAppointmentLabel.setText(
                    DATE_FMT.format(next.getDateHeure()) + " à "
                            + TIME_FMT.format(next.getDateHeure()) + "\n"
                            + next.getMedecinNom() + " · " + next.getSpecialite());
        }
    }

    @FXML
    private void onReset() {
        fromPicker.setValue(null);
        toPicker.setValue(null);
        doctorFilter.setValue(null);
        statusFilter.setValue("Tous les statuts");
        refresh();
    }

    private void openAppointmentDetails(RendezVous appointment) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController controller = loader.getController();
            controller.setRdv(appointment);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Détails du rendez-vous");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (controller.isSaved()) refresh();
        } catch (IOException e) {
            messageLabel.setText("Impossible d'ouvrir les détails : " + e.getMessage());
        }
    }

    @FXML
    private void onClose() {
        ((Stage) patientLabel.getScene().getWindow()).close();
    }
}

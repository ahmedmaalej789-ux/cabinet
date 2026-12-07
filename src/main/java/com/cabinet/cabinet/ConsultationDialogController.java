package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.model.Consultation;
import com.cabinet.cabinet.service.MedicalRecordService;
import com.cabinet.cabinet.service.UserSession;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class ConsultationDialogController {
    @FXML private Label titleLabel, patientLabel, statusLabel;
    @FXML private ComboBox<Medecin> doctorBox;
    @FXML private ComboBox<RendezVous> appointmentBox;
    @FXML private DatePicker datePicker;
    @FXML private ComboBox<String> timeBox;
    @FXML private TextArea diagnosisField, notesField, recommendationsField, followUpField;

    private final MedicalRecordService service = new MedicalRecordService();
    private final MedecinDAO medecinDAO = new MedecinDAO();
    private final RendezVousDAO rendezVousDAO = new RendezVousDAO();
    private Patient patient;
    private Consultation consultation;
    private boolean saved;

    @FXML
    private void initialize() {
        doctorBox.setConverter(new StringConverter<>() {
            @Override public String toString(Medecin doctor) {
                return doctor == null ? "" : doctor.getNom() + " " + doctor.getPrenom()
                        + " · " + doctor.getSpecialite();
            }
            @Override public Medecin fromString(String value) { return null; }
        });
        appointmentBox.setConverter(new StringConverter<>() {
            @Override public String toString(RendezVous appointment) {
                return appointment == null ? "Consultation libre"
                        : "RDV " + appointment.getId() + " · "
                        + appointment.getDateHeure() + " · " + appointment.getMedecinNom();
            }
            @Override public RendezVous fromString(String value) { return null; }
        });
        List<String> times = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            times.add(String.format("%02d:00", hour));
            times.add(String.format("%02d:30", hour));
        }
        timeBox.setItems(FXCollections.observableArrayList(times));
        datePicker.setValue(LocalDate.now());
        timeBox.setValue(LocalTime.now().withSecond(0).withNano(0)
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        loadOptions();
    }

    public void setPatient(Patient patient, Consultation consultation) {
        this.patient = patient;
        this.consultation = consultation;
        patientLabel.setText(patient.getNom() + " " + patient.getPrenom()
                + " · " + patient.getTelephone());
        if (consultation != null) {
            datePicker.setValue(consultation.consultationDate().toLocalDate());
            timeBox.setValue(consultation.consultationDate().toLocalTime()
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
            diagnosisField.setText(consultation.diagnosis());
            notesField.setText(consultation.clinicalNotes());
            recommendationsField.setText(consultation.treatmentRecommendations());
            followUpField.setText(consultation.followUpInstructions());
            titleLabel.setText("Détail / modification de la consultation");
            appointmentBox.setDisable(true);
        }
        loadAppointments();
    }

    public boolean isSaved() { return saved; }

    @FXML
    private void onSave() {
        if (patient == null || doctorBox.getValue() == null || datePicker.getValue() == null
                || timeBox.getValue() == null) {
            showError("Choisissez le patient, le médecin, la date et l'heure.");
            return;
        }
        LocalDateTime dateTime = LocalDateTime.of(
                datePicker.getValue(), LocalTime.parse(timeBox.getValue()));
        RendezVous appointment = appointmentBox.getValue();
        Integer appointmentId = appointment == null ? null : appointment.getId();
        Medecin doctor = doctorBox.getValue();
        statusLabel.setText("Enregistrement…");
        Task<Long> task = new Task<>() {
            @Override
            protected Long call() throws SQLException {
                if (consultation == null) {
                    return service.createConsultation(patient.getTelephone(),
                            doctor.getMatricule(), appointmentId, dateTime,
                            diagnosisField.getText(), notesField.getText(),
                            recommendationsField.getText(), followUpField.getText());
                }
                service.updateConsultation(new Consultation(consultation.id(),
                        patient.getTelephone(), doctor.getMatricule(),
                        consultation.appointmentId(), dateTime, diagnosisField.getText(),
                        notesField.getText(), recommendationsField.getText(),
                        followUpField.getText(), consultation.doctorName(),
                        consultation.specialty()));
                return consultation.id();
            }
        };
        task.setOnSucceeded(event -> {
            saved = true;
            close();
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Enregistrement impossible");
            showError(task.getException() == null ? "Erreur inconnue."
                    : task.getException().getMessage());
        });
        start(task, "consultation-save");
    }

    @FXML private void onClose() { close(); }

    private void loadOptions() {
        Task<List<Medecin>> task = new Task<>() {
            @Override
            protected List<Medecin> call() throws SQLException {
                return medecinDAO.findAll();
            }
        };
        task.setOnSucceeded(event -> {
            doctorBox.setItems(FXCollections.observableArrayList(task.getValue()));
            String doctorId = consultation != null
                    ? consultation.matriculeMedecin()
                    : UserSession.getInstance().isDoctor()
                            ? UserSession.getInstance().getCurrentUser().getMatriculeMedecin()
                            : null;
            if (doctorId != null) {
                task.getValue().stream()
                        .filter(doctor -> doctor.getMatricule().equals(doctorId))
                        .findFirst().ifPresent(doctorBox::setValue);
                doctorBox.setDisable(true);
            }
        });
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "consultation-doctors-load");
    }

    private void loadAppointments() {
        if (patient == null) return;
        Task<List<RendezVous>> task = new Task<>() {
            @Override
            protected List<RendezVous> call() throws SQLException {
                String doctorId = consultation != null
                        ? consultation.matriculeMedecin()
                        : UserSession.getInstance().isDoctor()
                                ? UserSession.getInstance().getCurrentUser()
                                        .getMatriculeMedecin()
                                : null;
                return rendezVousDAO.findByPatient(patient.getTelephone()).stream()
                        .filter(appointment -> "Effectué".equals(appointment.getStatut()))
                        .filter(appointment -> doctorId == null
                                || doctorId.equals(appointment.getMatriculeMedecin()))
                        .toList();
            }
        };
        task.setOnSucceeded(event -> {
            List<RendezVous> appointments = new ArrayList<>();
            appointments.add(null);
            appointments.addAll(task.getValue());
            appointmentBox.setItems(FXCollections.observableArrayList(appointments));
            appointmentBox.setValue(null);
            if (consultation != null && consultation.appointmentId() != null) {
                appointments.stream()
                        .filter(appointment -> appointment.getId()
                                == consultation.appointmentId())
                        .findFirst().ifPresent(appointmentBox::setValue);
            }
        });
        task.setOnFailed(event -> showError(message(task.getException())));
        start(task, "consultation-appointments-load");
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
        alert.setHeaderText("Consultation");
        alert.showAndWait();
    }

    private void close() {
        ((Stage) patientLabel.getScene().getWindow()).close();
    }
}

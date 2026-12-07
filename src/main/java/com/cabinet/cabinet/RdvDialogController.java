package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.AppointmentCreationService;
import com.cabinet.cabinet.service.AppointmentManagementService;
import com.cabinet.cabinet.service.DoctorScheduleService;
import com.cabinet.cabinet.service.NotificationService;
import com.cabinet.cabinet.util.UiMotion;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class RdvDialogController {
    @FXML private Label titleLabel, messageLabel;
    @FXML private ComboBox<Medecin> medecinBox;
    @FXML private ComboBox<Patient> patientBox;
    @FXML private CheckBox newPatientCheckBox;
    @FXML private VBox existingPatientSection, newPatientFields;
    @FXML private TextField newPatientTelephone, newPatientNom, newPatientPrenom;
    @FXML private DatePicker newPatientDateNaissance;
    @FXML private DatePicker datePicker;
    @FXML private ComboBox<String> heureBox, statutBox;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final RendezVousDAO dao = new RendezVousDAO();
    private final DoctorScheduleService scheduleService = new DoctorScheduleService();
    private final AppointmentCreationService appointmentCreationService =
            new AppointmentCreationService();
    private final AppointmentManagementService appointmentService =
            new AppointmentManagementService();
    private final NotificationService notificationService = new NotificationService();
    private boolean editMode = false;
    private int rdvId = 0;
    private boolean saved = false;
    private RendezVous pendingAppointment;
    private Medecin pendingDoctor;

    @FXML
    private void initialize() {
        medecinBox.setConverter(new StringConverter<>() {
            @Override public String toString(Medecin m) {
                return m == null ? "" : m.getNom() + " " + m.getPrenom() + " — " + m.getSpecialite();
            }
            @Override public Medecin fromString(String s) { return null; }
        });
        patientBox.setConverter(new StringConverter<>() {
            @Override public String toString(Patient p) {
                return p == null ? "" : p.getNom() + " " + p.getPrenom() + " (" + p.getTelephone() + ")";
            }
            @Override public Patient fromString(String s) { return null; }
        });

        StringConverter<LocalDate> dateConverter = new StringConverter<>() {
            @Override public String toString(LocalDate d) {
                return d == null ? "" : FMT.format(d);
            }
            @Override public LocalDate fromString(String s) {
                try {
                    return (s == null || s.isBlank()) ? null : LocalDate.parse(s.trim(), FMT);
                } catch (Exception e) {
                    return null;
                }
            }
        };
        newPatientDateNaissance.setConverter(dateConverter);
        datePicker.setConverter(new StringConverter<>() {
            @Override public String toString(LocalDate d) { return d == null ? "" : FMT.format(d); }
            @Override public LocalDate fromString(String s) {
                try { return (s == null || s.isBlank()) ? null : LocalDate.parse(s.trim(), FMT); }
                catch (Exception e) { return null; }
            }
        });
        newPatientCheckBox.selectedProperty().addListener((obs, wasSelected, isSelected) -> {
            existingPatientSection.setVisible(!isSelected);
            existingPatientSection.setManaged(!isSelected);
            newPatientFields.setVisible(isSelected);
            newPatientFields.setManaged(isSelected);
            if (isSelected) UiMotion.reveal(newPatientFields);
            messageLabel.setText("");
        });

        // Offer half-hour slots throughout the day; configured schedules are validated on save.
        for (int h = 0; h < 24; h++) {
            heureBox.getItems().add(String.format("%02d:00", h));
            heureBox.getItems().add(String.format("%02d:30", h));
        }

        statutBox.setItems(FXCollections.observableArrayList("Planifié", "Effectué", "Annulé"));
        statutBox.setValue("Planifié");
        Task<AppointmentOptions> task = new Task<>() {
            @Override
            protected AppointmentOptions call() throws SQLException {
                return new AppointmentOptions(new MedecinDAO().findAll(),
                        new PatientDAO().findAll());
            }
        };
        task.setOnSucceeded(event -> {
            medecinBox.setItems(FXCollections.observableArrayList(
                    task.getValue().doctors()));
            patientBox.setItems(FXCollections.observableArrayList(
                    task.getValue().patients()));
            if (pendingAppointment != null) selectAppointment(pendingAppointment);
            else if (pendingDoctor != null) selectDoctor(pendingDoctor);
        });
        task.setOnFailed(event -> {
            messageLabel.setText("Chargement des patients et médecins impossible.");
            task.getException().printStackTrace();
        });
        Thread thread = new Thread(task, "appointment-dialog-options");
        thread.setDaemon(true);
        thread.start();
    }

    // Edit mode: only the date/time and the status can change
    public void setRdv(RendezVous r) {
        pendingAppointment = r;
        editMode = true;
        rdvId = r.getId();
        titleLabel.setText("Modifier le rendez-vous");

        selectAppointment(r);
    }

    private void selectAppointment(RendezVous r) {
        medecinBox.getItems().stream()
                .filter(m -> m.getMatricule().equals(r.getMatriculeMedecin()))
                .findFirst().ifPresent(medecinBox::setValue);
        patientBox.getItems().stream()
                .filter(p -> p.getTelephone().equals(r.getTelephonePatient()))
                .findFirst().ifPresent(patientBox::setValue);
        medecinBox.setDisable(true);
        patientBox.setDisable(true);
        newPatientCheckBox.setDisable(true);

        datePicker.setValue(r.getDateHeure().toLocalDate());
        String heure = r.getDateHeure().toLocalTime().toString();   // e.g. "09:30"
        if (!heureBox.getItems().contains(heure)) heureBox.getItems().add(heure);
        heureBox.setValue(heure);
        statutBox.setValue(r.getStatut());
    }

    public void setCreationSlot(java.time.LocalDate date,
                                java.time.LocalTime time,
                                Medecin doctor) {
        editMode = false;
        rdvId = 0;
        titleLabel.setText("Nouveau rendez-vous");
        datePicker.setValue(date);
        String value = time.toString();
        if (!heureBox.getItems().contains(value)) {
            heureBox.getItems().add(value);
        }
        heureBox.setValue(value);
        if (doctor != null) {
            pendingDoctor = doctor;
            selectDoctor(doctor);
        }
        statutBox.setValue("Planifié");
    }

    public boolean isSaved() { return saved; }

    private void selectDoctor(Medecin doctor) {
        medecinBox.getItems().stream()
                .filter(item -> item.getMatricule().equals(doctor.getMatricule()))
                .findFirst().ifPresent(medecinBox::setValue);
    }

    @FXML
    private void onEnregistrer() {
        Medecin m = medecinBox.getValue();
        Patient p = patientBox.getValue();
        String heure = heureBox.getValue();
        String statut = statutBox.getValue();
        LocalDate date = datePicker.getConverter().fromString(datePicker.getEditor().getText());
        boolean creatingPatient = !editMode && newPatientCheckBox.isSelected();

        if (m == null || (!creatingPatient && p == null) || heure == null) {
            messageLabel.setText("Veuillez choisir le médecin, le patient et l'heure.");
            return;
        }
        if (date == null) {
            messageLabel.setText("Date invalide (format jj/mm/aaaa).");
            return;
        }
        Patient newPatient = creatingPatient ? readNewPatient() : null;
        if (creatingPatient && newPatient == null) return;

        LocalDateTime dateHeure = LocalDateTime.of(date, LocalTime.parse(heure));
        if ("Planifié".equals(statut) && dateHeure.isBefore(LocalDateTime.now())) {
            messageLabel.setText("Un rendez-vous planifié doit être dans le futur.");
            return;
        }

        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                com.cabinet.cabinet.service.UserSession.getInstance()
                        .requireAppointmentManagement();
                if ("Planifié".equals(statut) && !creatingPatient) {
                    scheduleService.validateAppointment(
                            m.getMatricule(), dateHeure, editMode ? rdvId : 0);
                }
                if (editMode) {
                    appointmentService.update(rdvId, dateHeure, statut);
                    notificationService.appointmentModified(rdvId);
                    return rdvId;
                }
                int appointmentId = creatingPatient
                        ? appointmentCreationService.createWithNewPatient(
                                m.getMatricule(), newPatient, dateHeure, statut)
                        : appointmentService.create(
                                m.getMatricule(), p.getTelephone(), dateHeure, statut);
                notificationService.appointmentCreated(appointmentId);
                return appointmentId;
            }
        };
        messageLabel.setText("Enregistrement du rendez-vous…");
        task.setOnSucceeded(event -> {
            saved = true;
            close();
        });
        task.setOnFailed(event -> {
            Throwable failure = task.getException();
            if (failure instanceof SQLException sql && sql.getErrorCode() == 1062) {
                messageLabel.setText("Ce numéro de téléphone existe déjà.");
            } else {
                messageLabel.setText(failure == null || failure.getMessage() == null
                        ? "Erreur d'enregistrement." : failure.getMessage());
            }
        });
        Thread thread = new Thread(task, "appointment-save");
        thread.setDaemon(true);
        thread.start();
    }

    private Patient readNewPatient() {
        String telephone = newPatientTelephone.getText().trim();
        String nom = newPatientNom.getText().trim();
        String prenom = newPatientPrenom.getText().trim();
        LocalDate naissance = newPatientDateNaissance.getConverter()
                .fromString(newPatientDateNaissance.getEditor().getText());
        if (telephone.isEmpty() || nom.isEmpty() || prenom.isEmpty() || naissance == null) {
            messageLabel.setText("Veuillez remplir toutes les informations du nouveau patient.");
            return null;
        }
        if (naissance.isAfter(LocalDate.now())) {
            messageLabel.setText("La date de naissance ne peut pas être dans le futur.");
            return null;
        }
        return new Patient(telephone, nom, prenom, naissance);
    }

    @FXML private void onAnnuler() { close(); }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }

    private record AppointmentOptions(
            java.util.List<Medecin> doctors, java.util.List<Patient> patients) {}
}

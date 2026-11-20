package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.PatientDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.DoctorScheduleService;
import com.cabinet.cabinet.service.NotificationService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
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
    @FXML private DatePicker datePicker;
    @FXML private ComboBox<String> heureBox, statutBox;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final RendezVousDAO dao = new RendezVousDAO();
    private final DoctorScheduleService scheduleService = new DoctorScheduleService();
    private final NotificationService notificationService = new NotificationService();
    private boolean editMode = false;
    private int rdvId = 0;
    private boolean saved = false;

    @FXML
    private void initialize() {
        try {
            medecinBox.setItems(FXCollections.observableArrayList(new MedecinDAO().findAll()));
            patientBox.setItems(FXCollections.observableArrayList(new PatientDAO().findAll()));
        } catch (IllegalArgumentException e) {
            messageLabel.setText(e.getMessage());
        } catch (SQLException e) {
            messageLabel.setText("Erreur de base de données.");
            e.printStackTrace();
        }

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

        datePicker.setConverter(new StringConverter<>() {
            @Override public String toString(LocalDate d) { return d == null ? "" : FMT.format(d); }
            @Override public LocalDate fromString(String s) {
                try { return (s == null || s.isBlank()) ? null : LocalDate.parse(s.trim(), FMT); }
                catch (Exception e) { return null; }
            }
        });

        // Time slots every 30 min, 08:00 to 18:30
        for (int h = 8; h <= 18; h++) {
            heureBox.getItems().add(String.format("%02d:00", h));
            heureBox.getItems().add(String.format("%02d:30", h));
        }

        statutBox.setItems(FXCollections.observableArrayList("Planifié", "Effectué", "Annulé"));
        statutBox.setValue("Planifié");
    }

    // Edit mode: only the date/time and the status can change
    public void setRdv(RendezVous r) {
        editMode = true;
        rdvId = r.getId();
        titleLabel.setText("Modifier le rendez-vous");

        medecinBox.getItems().stream()
                .filter(m -> m.getMatricule().equals(r.getMatriculeMedecin()))
                .findFirst().ifPresent(medecinBox::setValue);
        patientBox.getItems().stream()
                .filter(p -> p.getTelephone().equals(r.getTelephonePatient()))
                .findFirst().ifPresent(patientBox::setValue);
        medecinBox.setDisable(true);
        patientBox.setDisable(true);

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
            medecinBox.setValue(doctor);
        }
        statutBox.setValue("Planifié");
    }

    public boolean isSaved() { return saved; }

    @FXML
    private void onEnregistrer() {
        Medecin m = medecinBox.getValue();
        Patient p = patientBox.getValue();
        String heure = heureBox.getValue();
        String statut = statutBox.getValue();
        LocalDate date = datePicker.getConverter().fromString(datePicker.getEditor().getText());

        if (m == null || p == null || heure == null) {
            messageLabel.setText("Veuillez choisir le médecin, le patient et l'heure.");
            return;
        }
        if (date == null) {
            messageLabel.setText("Date invalide (format jj/mm/aaaa).");
            return;
        }
        LocalDateTime dateHeure = LocalDateTime.of(date, LocalTime.parse(heure));
        if ("Planifié".equals(statut) && dateHeure.isBefore(LocalDateTime.now())) {
            messageLabel.setText("Un rendez-vous planifié doit être dans le futur.");
            return;
        }

        try {
            if ("Planifié".equals(statut)) {
                scheduleService.validateAppointment(
                        m.getMatricule(), dateHeure, editMode ? rdvId : 0);
            }
            if (editMode) {
                dao.update(rdvId, dateHeure, statut);
                notificationService.appointmentModified(rdvId);
            } else {
                int appointmentId = dao.insert(
                        m.getMatricule(), p.getTelephone(), dateHeure, statut);
                notificationService.appointmentCreated(appointmentId);
            }
            saved = true;
            close();
        } catch (IllegalArgumentException e) {
            messageLabel.setText(e.getMessage());
        } catch (SQLException e) {
            messageLabel.setText("Erreur de base de données.");
            e.printStackTrace();
        }
    }

    @FXML private void onAnnuler() { close(); }

    private void close() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}

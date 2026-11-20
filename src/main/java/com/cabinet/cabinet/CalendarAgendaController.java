package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.CalendarAgendaService;
import com.cabinet.cabinet.service.DoctorScheduleService;
import com.cabinet.cabinet.service.NotificationService;
import com.cabinet.cabinet.service.UserSession;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

public class CalendarAgendaController {
    @FXML private Label periodLabel, messageLabel;
    @FXML private ToggleButton dailyToggle, weeklyToggle;
    @FXML private ComboBox<Medecin> doctorFilter;
    @FXML private ScrollPane scrollPane;
    @FXML private GridPane calendarGrid;

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm");

    private final CalendarAgendaService calendarService = new CalendarAgendaService();
    private final DoctorScheduleService scheduleService = new DoctorScheduleService();
    private final NotificationService notificationService = new NotificationService();
    private LocalDate selectedDate = LocalDate.now();
    private boolean weeklyView = true;
    private final ToggleGroup viewGroup = new ToggleGroup();

    @FXML
    private void initialize() {
        dailyToggle.setToggleGroup(viewGroup);
        weeklyToggle.setToggleGroup(viewGroup);
        weeklyToggle.setSelected(true);

        doctorFilter.setItems(FXCollections.observableArrayList());
        doctorFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Medecin doctor) {
                return doctor == null ? "Tous les médecins"
                        : "Dr. " + doctor.getNom() + " " + doctor.getPrenom();
            }
            @Override
            public Medecin fromString(String text) {
                return null;
            }
        });
        doctorFilter.valueProperty().addListener((obs, oldValue, value) -> refresh());

        Task<List<Medecin>> doctorsTask = new Task<>() {
            @Override
            protected List<Medecin> call() throws Exception {
                return calendarService.listDoctors();
            }
        };
        doctorsTask.setOnSucceeded(event -> {
            doctorFilter.setItems(FXCollections.observableArrayList(doctorsTask.getValue()));
            refresh();
        });
        doctorsTask.setOnFailed(event ->
                messageLabel.setText("Erreur de chargement des médecins."));
        new Thread(doctorsTask, "calendar-load-doctors").start();
    }

    @FXML
    private void onDaily() {
        dailyToggle.setSelected(true);
        weeklyView = false;
        refresh();
    }

    @FXML
    private void onWeekly() {
        weeklyToggle.setSelected(true);
        weeklyView = true;
        refresh();
    }

    @FXML
    private void onPrevious() {
        selectedDate = calendarService.previous(selectedDate, weeklyView);
        refresh();
    }

    @FXML
    private void onNext() {
        selectedDate = calendarService.next(selectedDate, weeklyView);
        refresh();
    }

    @FXML
    private void onToday() {
        selectedDate = LocalDate.now();
        refresh();
    }

    private void refresh() {
        if (calendarGrid == null) return;
        LocalDate start = weeklyView ? calendarService.startOfWeek(selectedDate) : selectedDate;
        LocalDate end = weeklyView ? start.plusDays(6) : selectedDate;
        String matricule = doctorFilter.getValue() == null
                ? null : doctorFilter.getValue().getMatricule();

        periodLabel.setText(weeklyView
                ? "Semaine du " + DATE_FMT.format(start) + " au " + DATE_FMT.format(end)
                : DATE_FMT.format(selectedDate));
        messageLabel.setText("");

        Task<List<RendezVous>> appointmentsTask = new Task<>() {
            @Override
            protected List<RendezVous> call() throws Exception {
                return calendarService.getAppointments(start, end, matricule);
            }
        };
        appointmentsTask.setOnSucceeded(event -> {
            if (weeklyView) renderWeek(start, appointmentsTask.getValue());
            else renderDay(selectedDate, appointmentsTask.getValue());
        });
        appointmentsTask.setOnFailed(event ->
                messageLabel.setText("Impossible de charger le calendrier."));
        new Thread(appointmentsTask, "calendar-load-appointments").start();
    }

    private void renderWeek(LocalDate start, List<RendezVous> appointments) {
        calendarGrid.getChildren().clear();
        calendarGrid.getColumnConstraints().clear();
        calendarGrid.getRowConstraints().clear();
        calendarGrid.setPadding(new Insets(4));

        for (int dayIndex = 0; dayIndex < 7; dayIndex++) {
            LocalDate date = start.plusDays(dayIndex);
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / 7.0);
            column.setHgrow(Priority.ALWAYS);
            calendarGrid.getColumnConstraints().add(column);

            VBox dayCard = new VBox(6);
            dayCard.setPadding(new Insets(10));
            dayCard.getStyleClass().add("calendar-day");
            dayCard.setMinHeight(360);

            Label dayName = new Label(date.getDayOfWeek()
                    .getDisplayName(TextStyle.SHORT, Locale.FRENCH)
                    + " " + date.getDayOfMonth());
            dayName.getStyleClass().add("calendar-day-title");
            dayCard.getChildren().add(dayName);
            addAvailabilityLabel(dayCard, date);

            boolean hasAppointment = false;
            for (RendezVous appointment : appointments) {
                if (appointment.getDateHeure().toLocalDate().equals(date)) {
                    hasAppointment = true;
                    dayCard.getChildren().add(createAppointmentCard(appointment));
                }
            }
            if (!hasAppointment) {
                Label empty = new Label("Aucun rendez-vous");
                empty.getStyleClass().add("calendar-empty");
                dayCard.getChildren().add(empty);
            }
            dayCard.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2) {
                    selectedDate = date;
                    dailyToggle.setSelected(true);
                    weeklyView = false;
                    refresh();
                }
            });
            calendarGrid.add(dayCard, dayIndex, 0);
        }
    }

    private void renderDay(LocalDate date, List<RendezVous> appointments) {
        calendarGrid.getChildren().clear();
        calendarGrid.getColumnConstraints().clear();
        calendarGrid.getRowConstraints().clear();
        calendarGrid.setPadding(new Insets(4));

        VBox agenda = new VBox(4);
        agenda.setPadding(new Insets(10));
        agenda.getStyleClass().add("calendar-day");

        Label title = new Label(date.getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.FRENCH)
                + " " + DATE_FMT.format(date));
        title.getStyleClass().add("calendar-day-title");
        agenda.getChildren().add(title);
        addAvailabilityLabel(agenda, date);

        for (LocalTime time = LocalTime.of(8, 0);
             time.isBefore(LocalTime.of(19, 0));
             time = time.plusMinutes(30)) {
            HBox slot = new HBox(10);
            slot.setAlignment(Pos.CENTER_LEFT);
            slot.setPadding(new Insets(5, 8, 5, 8));
            slot.setMinHeight(44);
            slot.getStyleClass().add("calendar-slot");

            Label timeLabel = new Label(TIME_FMT.format(time));
            timeLabel.setPrefWidth(55);
            timeLabel.getStyleClass().add("calendar-time");
            slot.getChildren().add(timeLabel);

            boolean occupied = false;
            LocalDateTime slotStart = date.atTime(time);
            for (RendezVous appointment : appointments) {
                if (appointment.getDateHeure().equals(slotStart)) {
                    occupied = true;
                    slot.getChildren().add(createAppointmentCard(appointment));
                }
            }
            if (!occupied) {
                LocalTime slotTime = time;
                Button create = new Button("+");
                create.getStyleClass().add("calendar-add-slot");
                create.setOnAction(event -> openCreateSlot(date, slotTime));
                slot.getChildren().add(create);
            }
            agenda.getChildren().add(slot);
        }
        calendarGrid.add(agenda, 0, 0);
        ColumnConstraints column = new ColumnConstraints();
        column.setPercentWidth(100);
        column.setHgrow(Priority.ALWAYS);
        calendarGrid.getColumnConstraints().add(column);
    }

    private void addAvailabilityLabel(VBox dayCard, LocalDate date) {
        Medecin selected = doctorFilter.getValue();
        if (selected == null) {
            Label general = new Label("Disponibilité selon le planning de chaque médecin");
            general.getStyleClass().add("calendar-empty");
            dayCard.getChildren().add(general);
            return;
        }
        Task<List<String>> availabilityTask = new Task<>() {
            @Override
            protected List<String> call() throws Exception {
                List<String> details = new java.util.ArrayList<>();
                scheduleService.getPeriods(selected.getMatricule()).stream()
                        .filter(period -> period.dayOfWeek()
                                == date.getDayOfWeek().getValue())
                        .forEach(period -> details.add(
                                period.periodType().name().equals("WORK")
                                        ? "Travail " + period.startTime() + "-" + period.endTime()
                                        : "Pause " + period.startTime() + "-" + period.endTime()));
                scheduleService.getUnavailability(selected.getMatricule(), date).stream()
                        .forEach(unavailable -> details.add(
                                unavailable.kind() + " " + unavailable.startTime()
                                        + "-" + unavailable.endTime()
                                        + (unavailable.reason() == null
                                        ? "" : " " + unavailable.reason())));
                return details.isEmpty() ? List.of("Aucun planning configuré") : details;
            }
        };
        availabilityTask.setOnSucceeded(event -> {
            for (String detail : availabilityTask.getValue()) {
                Label label = new Label(detail);
                label.getStyleClass().add("calendar-availability");
                dayCard.getChildren().add(label);
            }
        });
        new Thread(availabilityTask, "calendar-load-availability").start();
    }

    private VBox createAppointmentCard(RendezVous appointment) {
        VBox card = new VBox(2);
        card.getStyleClass().add("calendar-appointment");
        card.setPadding(new Insets(6));

        String css = switch (appointment.getStatut()) {
            case "Effectué" -> "calendar-appointment-effectue";
            case "Annulé" -> "calendar-appointment-annule";
            default -> "calendar-appointment-planifie";
        };
        card.getStyleClass().add(css);

        Label time = new Label(TIME_FMT.format(appointment.getDateHeure()));
        time.getStyleClass().add("calendar-appointment-time");
        Label patient = new Label(appointment.getPatientNom());
        patient.setWrapText(true);
        Label doctor = new Label("Dr. " + appointment.getMedecinNom());
        doctor.setWrapText(true);
        Label status = new Label(appointment.getStatut());
        status.getStyleClass().add("calendar-appointment-status");

        card.getChildren().addAll(time, patient, doctor, status);
        card.setOnMouseClicked(event -> openDetails(appointment));
        ContextMenu menu = new ContextMenu();
        MenuItem cancel = new MenuItem("Annuler le rendez-vous");
        cancel.setOnAction(event -> cancelAppointment(appointment));
        menu.getItems().add(cancel);
        card.setOnContextMenuRequested(event ->
                menu.show(card, event.getScreenX(), event.getScreenY()));
        return card;
    }

    private void openCreateSlot(LocalDate date, LocalTime time) {
        openAppointmentDialog(null, date, time);
    }

    private void openDetails(RendezVous appointment) {
        openAppointmentDialog(appointment, null, null);
    }

    private void openAppointmentDialog(
            RendezVous appointment, LocalDate date, LocalTime time) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController controller = loader.getController();
            if (appointment != null) controller.setRdv(appointment);
            else controller.setCreationSlot(date, time, doctorFilter.getValue());

            Stage dialog = new Stage();
            dialog.initOwner(calendarGrid.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(appointment == null
                    ? "Nouveau rendez-vous" : "Modifier le rendez-vous");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();
            if (controller.isSaved()) refresh();
        } catch (IOException e) {
            messageLabel.setText("Impossible d'ouvrir le rendez-vous : " + e.getMessage());
        }
    }

    private void cancelAppointment(RendezVous appointment) {
        Alert confirmation = new Alert(
                Alert.AlertType.CONFIRMATION,
                "Annuler le rendez-vous de " + appointment.getPatientNom()
                        + " du " + DATE_FMT.format(appointment.getDateHeure())
                        + " ?", ButtonType.YES, ButtonType.NO);
        confirmation.setHeaderText(null);
        if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                calendarService.cancelAppointment(appointment.getId());
                notificationService.appointmentCancelled(appointment.getId());
                return null;
            }
        };
        task.setOnSucceeded(event -> refresh());
        task.setOnFailed(event ->
                messageLabel.setText("Impossible d'annuler le rendez-vous."));
        new Thread(task, "calendar-cancel-appointment").start();
    }
}

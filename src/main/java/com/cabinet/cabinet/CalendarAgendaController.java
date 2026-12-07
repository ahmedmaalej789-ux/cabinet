package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import com.cabinet.cabinet.service.CalendarAgendaService;
import com.cabinet.cabinet.service.DoctorScheduleService;
import com.cabinet.cabinet.service.NotificationService;
import com.cabinet.cabinet.util.UiMotion;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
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
import java.sql.SQLException;
import javafx.util.StringConverter;
import javafx.util.Duration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CalendarAgendaController {
    @FXML private Label periodLabel, messageLabel, pulseDateLabel, pulseSummaryLabel,
            pulseAppointmentCount, pulseDoctorCount, pulseNextLabel,
            pulsePatientLabel, pulseDoctorLabel, pulseSpecialtyLabel,
            pulseTimeLabel, pulseStatusLabel;
    @FXML private ToggleButton dailyToggle, weeklyToggle;
    @FXML private ComboBox<Medecin> doctorFilter;
    @FXML private GridPane calendarGrid;
    @FXML private ScrollPane scrollPane;
    @FXML private Button pulseOpenButton;
    @FXML private VBox pulsePanel;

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
    private int navigationDirection;
    private boolean navigationTransitioning;
    private long refreshGeneration;
    private Timeline nowClock;
    private RendezVous selectedAppointment;
    private List<Medecin> doctors = List.of();
    private HBox nowMarker;
    private int pulseLaneCount;

    private record DailySnapshot(
            List<RendezVous> appointments,
            List<Medecin> doctors,
            Map<String, List<DoctorSchedulePeriod>> periods,
            Map<String, List<DoctorUnavailability>> unavailability) {}

    @FXML
    private void initialize() {
        dailyToggle.setToggleGroup(viewGroup);
        weeklyToggle.setToggleGroup(viewGroup);
        weeklyToggle.setSelected(true);
        nowClock = new Timeline(new KeyFrame(Duration.seconds(30), event -> updateNowMarker()));
        nowClock.setCycleCount(Timeline.INDEFINITE);
        calendarGrid.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene == null) nowClock.stop();
            else {
                nowClock.play();
                updateNowMarker();
            }
        });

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
            doctors = List.copyOf(doctorsTask.getValue());
            doctorFilter.setItems(FXCollections.observableArrayList(doctors));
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
        navigateTo(calendarService.previous(selectedDate, weeklyView));
    }

    @FXML
    private void onNext() {
        navigateTo(calendarService.next(selectedDate, weeklyView));
    }

    @FXML
    private void onToday() {
        navigateTo(LocalDate.now());
    }

    private void navigateTo(LocalDate date) {
        if (navigationTransitioning) return;
        int direction = date.isAfter(selectedDate) ? 1 : date.isBefore(selectedDate) ? -1 : 0;
        selectedDate = date;
        if (direction == 0 || calendarGrid.getChildren().isEmpty()) {
            refresh();
            return;
        }
        navigationDirection = direction;
        navigationTransitioning = true;

        FadeTransition fadeOut = new FadeTransition(Duration.millis(120), calendarGrid);
        fadeOut.setToValue(0.35);
        fadeOut.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition slideOut = new TranslateTransition(Duration.millis(140), calendarGrid);
        slideOut.setToX(-direction * 24);
        slideOut.setInterpolator(Interpolator.EASE_OUT);
        ParallelTransition transition = new ParallelTransition(fadeOut, slideOut);
        transition.setOnFinished(event -> refresh());
        transition.play();
    }

    private void refresh() {
        if (calendarGrid == null) return;
        long generation = ++refreshGeneration;
        LocalDate requestedDate = selectedDate;
        boolean requestedWeeklyView = weeklyView;
        LocalDate start = requestedWeeklyView
                ? calendarService.startOfWeek(requestedDate) : requestedDate;
        LocalDate end = requestedWeeklyView ? start.plusDays(6) : requestedDate;
        String matricule = doctorFilter.getValue() == null
                ? null : doctorFilter.getValue().getMatricule();

        periodLabel.setText(requestedWeeklyView
                ? "Semaine du " + DATE_FMT.format(start) + " au " + DATE_FMT.format(end)
                : DATE_FMT.format(requestedDate));
        messageLabel.setText("");

        if (!requestedWeeklyView) {
            List<Medecin> dayDoctors = doctorFilter.getValue() == null
                    ? doctors
                    : List.of(doctorFilter.getValue());
            Task<DailySnapshot> pulseTask = new Task<>() {
                @Override
                protected DailySnapshot call() throws Exception {
                    List<RendezVous> appointments =
                            calendarService.getAppointments(start, end, matricule);
                    Map<String, List<DoctorSchedulePeriod>> periods = new HashMap<>();
                    Map<String, List<DoctorUnavailability>> unavailability = new HashMap<>();
                    for (Medecin doctor : dayDoctors) {
                        periods.put(doctor.getMatricule(), scheduleService
                                .getPeriods(doctor.getMatricule()).stream()
                                .filter(period -> period.dayOfWeek()
                                        == requestedDate.getDayOfWeek().getValue())
                                .toList());
                        unavailability.put(doctor.getMatricule(),
                                scheduleService.getUnavailability(
                                        doctor.getMatricule(), requestedDate));
                    }
                    return new DailySnapshot(
                            appointments, dayDoctors, periods, unavailability);
                }
            };
            pulseTask.setOnSucceeded(event -> {
                if (generation != refreshGeneration) return;
                renderPulseDay(requestedDate, pulseTask.getValue());
                animateCalendarIn();
            });
            pulseTask.setOnFailed(event -> {
                if (generation != refreshGeneration) return;
                messageLabel.setText("Impossible de charger le planning de la journée.");
                calendarGrid.setOpacity(1);
                calendarGrid.setTranslateX(0);
                navigationDirection = 0;
                navigationTransitioning = false;
            });
            new Thread(pulseTask, "calendar-load-clinic-pulse").start();
            return;
        }

        Task<List<RendezVous>> appointmentsTask = new Task<>() {
            @Override
            protected List<RendezVous> call() throws Exception {
                return calendarService.getAppointments(start, end, matricule);
            }
        };
        appointmentsTask.setOnSucceeded(event -> {
            if (generation != refreshGeneration) return;
            renderWeek(start, appointmentsTask.getValue());
            animateCalendarIn();
        });
        appointmentsTask.setOnFailed(event -> {
            if (generation != refreshGeneration) return;
            messageLabel.setText("Impossible de charger le calendrier.");
            calendarGrid.setOpacity(1);
            calendarGrid.setTranslateX(0);
            navigationDirection = 0;
            navigationTransitioning = false;
        });
        new Thread(appointmentsTask, "calendar-load-appointments").start();
    }

    private void animateCalendarIn() {
        updateNowMarker();
        if (navigationDirection == 0) return;
        int direction = navigationDirection;
        calendarGrid.setOpacity(0);
        calendarGrid.setTranslateX(direction * 24);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), calendarGrid);
        fadeIn.setToValue(1);
        fadeIn.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition slideIn =
                new TranslateTransition(Duration.millis(210), calendarGrid);
        slideIn.setToX(0);
        slideIn.setInterpolator(Interpolator.EASE_OUT);
        ParallelTransition transition = new ParallelTransition(fadeIn, slideIn);
        transition.setOnFinished(event -> {
            navigationDirection = 0;
            navigationTransitioning = false;
        });
        transition.play();
    }

    private void renderWeek(LocalDate start, List<RendezVous> appointments) {
        nowMarker = null;
        pulseLaneCount = 0;
        scrollPane.setFitToWidth(true);
        updatePulseSummary(selectedDate, appointments, List.of());
        pulseDateLabel.setText("Semaine du " + DATE_FMT.format(start)
                + " au " + DATE_FMT.format(start.plusDays(6)));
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
            UiMotion.reveal(dayCard);
            calendarGrid.add(dayCard, dayIndex, 0);
        }
        selectNextAppointment(appointments);
    }

    private void renderPulseDay(LocalDate date, DailySnapshot snapshot) {
        List<RendezVous> appointments = snapshot.appointments();
        List<Medecin> dayDoctors = snapshot.doctors();
        nowMarker = createNowMarker();
        pulseLaneCount = dayDoctors.size();
        scrollPane.setFitToWidth(false);
        calendarGrid.getChildren().clear();
        calendarGrid.getColumnConstraints().clear();
        calendarGrid.getRowConstraints().clear();
        calendarGrid.setPadding(new Insets(4));
        int laneCount = Math.max(1, dayDoctors.size());
        calendarGrid.setPrefWidth(Math.max(800, 82 + laneCount * 190));

        ColumnConstraints timeColumn = new ColumnConstraints(72);
        timeColumn.setMinWidth(72);
        timeColumn.setPrefWidth(72);
        calendarGrid.getColumnConstraints().add(timeColumn);
        for (int i = 0; i < dayDoctors.size(); i++) {
            ColumnConstraints lane = new ColumnConstraints(190);
            lane.setMinWidth(170);
            lane.setPrefWidth(190);
            lane.setHgrow(Priority.ALWAYS);
            calendarGrid.getColumnConstraints().add(lane);
        }

        Label timeHeader = new Label("HEURE");
        timeHeader.getStyleClass().add("pulse-time-header");
        calendarGrid.add(timeHeader, 0, 0);
        for (int lane = 0; lane < dayDoctors.size(); lane++) {
            Medecin doctor = dayDoctors.get(lane);
            VBox header = new VBox(3);
            header.getStyleClass().add("pulse-doctor-header");
            Label name = new Label("Dr. " + doctor.getPrenom() + " " + doctor.getNom());
            name.getStyleClass().add("pulse-doctor-name");
            Label specialty = new Label(doctor.getSpecialite());
            specialty.getStyleClass().add("pulse-doctor-specialty");
            Label count = new Label(appointments.stream()
                    .filter(appointment -> appointment.getMatriculeMedecin()
                            .equals(doctor.getMatricule()))
                    .count() + " rendez-vous");
            count.getStyleClass().add("pulse-doctor-count");
            header.getChildren().addAll(name, specialty, count);
            calendarGrid.add(header, lane + 1, 0);
        }
        RowConstraints headerRow = new RowConstraints(62);
        headerRow.setMinHeight(62);
        headerRow.setPrefHeight(62);
        calendarGrid.getRowConstraints().add(headerRow);

        for (int slotIndex = 0; slotIndex < 48; slotIndex++) {
            LocalTime slotStart = LocalTime.MIDNIGHT.plusMinutes(slotIndex * 30L);
            LocalTime slotEnd = slotStart.plusMinutes(30);
            int row = slotIndex + 1;
            RowConstraints rowConstraints = new RowConstraints(52);
            rowConstraints.setMinHeight(52);
            rowConstraints.setPrefHeight(52);
            rowConstraints.setMaxHeight(52);
            calendarGrid.getRowConstraints().add(rowConstraints);

            Label time = new Label(TIME_FMT.format(slotStart));
            time.getStyleClass().add("pulse-time-label");
            calendarGrid.add(time, 0, row);

            for (int laneIndex = 0; laneIndex < dayDoctors.size(); laneIndex++) {
                Medecin doctor = dayDoctors.get(laneIndex);
                String doctorId = doctor.getMatricule();
                List<DoctorSchedulePeriod> periods =
                        snapshot.periods().getOrDefault(doctorId, List.of());
                List<DoctorUnavailability> unavailable =
                        snapshot.unavailability().getOrDefault(doctorId, List.of());
                StackPane slot = new StackPane();
                slot.getStyleClass().add("pulse-slot");

                List<DoctorSchedulePeriod> workPeriods = periods.stream()
                        .filter(period -> period.periodType()
                                == DoctorSchedulePeriod.PeriodType.WORK)
                        .toList();
                boolean working = workPeriods.isEmpty()
                        || workPeriods.stream().anyMatch(period -> !slotStart.isBefore(period.startTime())
                                && !slotEnd.isAfter(period.endTime()));
                boolean breakTime = periods.stream()
                        .filter(period -> period.periodType()
                                == DoctorSchedulePeriod.PeriodType.BREAK)
                        .anyMatch(period -> period.overlaps(slotStart, slotEnd));
                DoctorUnavailability conflict = unavailable.stream()
                        .filter(item -> item.overlaps(slotStart, slotEnd))
                        .findFirst().orElse(null);
                DoctorSchedulePeriod activeBreak = periods.stream()
                        .filter(period -> period.periodType()
                                == DoctorSchedulePeriod.PeriodType.BREAK)
                        .filter(period -> period.overlaps(slotStart, slotEnd))
                        .findFirst().orElse(null);
                boolean appointmentPresent = appointments.stream()
                        .filter(appointment -> "Planifié".equals(appointment.getStatut()))
                        .anyMatch(appointment -> appointment.getMatriculeMedecin().equals(doctorId)
                                && appointment.getDateHeure().toLocalTime()
                                .isBefore(slotEnd)
                                && appointment.getDateHeure().toLocalTime()
                                .plusMinutes(30).isAfter(slotStart));

                if (!working) {
                    slot.getStyleClass().add("pulse-slot-off");
                    if (slotIndex == 0) addSlotCaption(slot, "Hors horaires", "pulse-slot-caption");
                } else if (breakTime || conflict != null) {
                    slot.getStyleClass().add("pulse-slot-break");
                    String caption = conflict != null
                            ? conflict.reason() == null ? conflict.kind().name() : conflict.reason()
                            : "Pause";
                    LocalTime unavailableStart = conflict == null
                            ? activeBreak == null ? null : activeBreak.startTime()
                            : conflict.startTime();
                    if (unavailableStart != null
                            && !unavailableStart.isBefore(slotStart)
                            && unavailableStart.isBefore(slotEnd)) {
                        addSlotCaption(slot, caption, "pulse-slot-caption");
                    }
                } else if (!appointmentPresent) {
                    Button add = new Button("+");
                    add.getStyleClass().add("pulse-slot-add");
                    add.setOnAction(event -> openCreateSlot(date, slotStart, doctor));
                    slot.getChildren().add(add);
                }

                for (RendezVous appointment : appointments) {
                    LocalTime appointmentTime = appointment.getDateHeure().toLocalTime();
                    if (appointment.getMatriculeMedecin().equals(doctorId)
                            && !appointmentTime.isBefore(slotStart)
                            && appointmentTime.isBefore(slotEnd)) {
                        slot.getChildren().add(createPulseAppointmentCard(appointment));
                    }
                }
                calendarGrid.add(slot, laneIndex + 1, row);
            }
        }

        if (dayDoctors.isEmpty()) {
            Label empty = new Label("Aucun médecin disponible");
            empty.getStyleClass().add("calendar-empty");
            calendarGrid.add(empty, 1, 1);
        }
        calendarGrid.add(nowMarker, 0, 1);
        GridPane.setColumnSpan(nowMarker, dayDoctors.size() + 1);
        GridPane.setHalignment(nowMarker, javafx.geometry.HPos.LEFT);
        updatePulseSummary(date, appointments, dayDoctors);
        selectNextAppointment(appointments);
        updateNowMarker();
    }

    private void updateNowMarker() {
        if (nowClock == null || nowMarker == null || weeklyView || pulseLaneCount < 1) return;
        LocalDateTime now = LocalDateTime.now();
        if (!selectedDate.equals(now.toLocalDate())) {
            nowMarker.setVisible(false);
            return;
        }

        long seconds = now.toLocalTime().toSecondOfDay();
        int slotIndex = Math.min((int) (seconds / 1800), 47);
        double progressInSlot = (seconds % 1800) / 1800.0;
        Label label = (Label) nowMarker.getChildren().getFirst();
        label.setText("MAINTENANT · " + TIME_FMT.format(now));
        nowMarker.setVisible(true);
        GridPane.setRowIndex(nowMarker, slotIndex + 1);
        nowMarker.setTranslateY(progressInSlot * 52 - 6);
    }

    private HBox createNowMarker() {
        HBox marker = new HBox(8);
        marker.setAlignment(Pos.CENTER_LEFT);
        marker.setMouseTransparent(true);
        marker.setMaxWidth(Double.MAX_VALUE);
        marker.getStyleClass().add("calendar-now-marker");
        Label label = new Label();
        label.getStyleClass().add("calendar-now-label");
        Region line = new Region();
        line.getStyleClass().add("calendar-now-line");
        HBox.setHgrow(line, Priority.ALWAYS);
        marker.getChildren().addAll(label, line);
        return marker;
    }

    private void addSlotCaption(StackPane slot, String text, String styleClass) {
        Label caption = new Label(text);
        caption.getStyleClass().add(styleClass);
        slot.getChildren().add(caption);
    }

    private void updatePulseSummary(
            LocalDate date, List<RendezVous> appointments, List<Medecin> dayDoctors) {
        pulseDateLabel.setText(date.equals(LocalDate.now())
                ? "Aujourd'hui" : date.getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.FRENCH)
                + " " + DATE_FMT.format(date));
        pulseAppointmentCount.setText(Integer.toString(appointments.size()));
        long activeDoctors = appointments.stream()
                .map(RendezVous::getMatriculeMedecin)
                .distinct()
                .count();
        pulseDoctorCount.setText(dayDoctors.isEmpty()
                ? Long.toString(activeDoctors)
                : Integer.toString(dayDoctors.size()));
        pulseSummaryLabel.setText(appointments.isEmpty()
                ? "Une journée calme. Les créneaux libres sont prêts à être planifiés."
                : appointments.size() + " rendez-vous · "
                + (dayDoctors.isEmpty() ? activeDoctors : dayDoctors.size())
                + " médecin(s) dans le planning.");

        LocalDateTime now = LocalDateTime.now();
        appointments.stream()
                .filter(appointment -> "Planifié".equals(appointment.getStatut()))
                .filter(appointment -> appointment.getDateHeure().isAfter(now))
                .min(Comparator.comparing(RendezVous::getDateHeure))
                .ifPresentOrElse(next -> pulseNextLabel.setText(
                                TIME_FMT.format(next.getDateHeure()) + " · "
                                        + next.getPatientNom() + "\n"
                                        + next.getMedecinNom() + " — "
                                        + next.getSpecialite()),
                        () -> pulseNextLabel.setText("Aucun rendez-vous à venir"));
    }

    private void selectNextAppointment(List<RendezVous> appointments) {
        LocalDateTime now = LocalDateTime.now();
        appointments.stream()
                .filter(appointment -> "Planifié".equals(appointment.getStatut()))
                .filter(appointment -> appointment.getDateHeure().isAfter(now))
                .min(Comparator.comparing(RendezVous::getDateHeure))
                .or(() -> appointments.stream()
                        .min(Comparator.comparing(RendezVous::getDateHeure)))
                .ifPresentOrElse(this::selectAppointment, () -> selectAppointment(null));
    }

    private void selectAppointment(RendezVous appointment) {
        selectedAppointment = appointment;
        if (appointment == null) {
            pulsePatientLabel.setText("Sélectionnez un rendez-vous");
            pulseDoctorLabel.setText("");
            pulseSpecialtyLabel.setText("");
            pulseTimeLabel.setText("");
            pulseStatusLabel.setText("");
            pulseStatusLabel.getStyleClass().setAll("badge");
            pulseOpenButton.setDisable(true);
            return;
        }

        pulsePatientLabel.setText(appointment.getPatientNom());
        pulseDoctorLabel.setText("Dr. " + appointment.getMedecinNom());
        pulseSpecialtyLabel.setText(appointment.getSpecialite());
        pulseTimeLabel.setText(DATE_FMT.format(appointment.getDateHeure())
                + " · " + TIME_FMT.format(appointment.getDateHeure())
                + " · 30 min");
        pulseStatusLabel.setText(appointment.getStatut());
        String badge = switch (appointment.getStatut()) {
            case "Effectué" -> "badge-effectue";
            case "Annulé" -> "badge-annule";
            default -> "badge-planifie";
        };
        pulseStatusLabel.getStyleClass().setAll("badge", badge);
        pulseOpenButton.setDisable(false);
    }

    @FXML
    private void onOpenSelected() {
        if (selectedAppointment != null) openAppointmentDialog(selectedAppointment, null, null);
    }

    private VBox createPulseAppointmentCard(RendezVous appointment) {
        VBox card = new VBox(3);
        card.setPadding(new Insets(6, 8, 6, 9));
        card.getStyleClass().add("pulse-appointment");
        String statusStyle = switch (appointment.getStatut()) {
            case "Effectué" -> "pulse-appointment-done";
            case "Annulé" -> "pulse-appointment-cancelled";
            default -> "pulse-appointment-planned";
        };
        card.getStyleClass().add(statusStyle);

        Label patient = new Label(appointment.getPatientNom());
        patient.getStyleClass().add("pulse-appointment-patient");
        patient.setWrapText(true);
        Label time = new Label(TIME_FMT.format(appointment.getDateHeure())
                + "  ·  30 min  ·  " + appointment.getStatut());
        time.getStyleClass().add("pulse-appointment-meta");
        card.getChildren().addAll(patient, time);
        UiMotion.reveal(card);
        UiMotion.installHoverEffects(card);
        card.setOnMouseClicked(event -> {
            selectAppointment(appointment);
            if (event.getClickCount() > 1) openDetails(appointment);
        });
        ContextMenu menu = new ContextMenu();
        MenuItem details = new MenuItem("Ouvrir les détails");
        details.setOnAction(event -> openDetails(appointment));
        MenuItem cancel = new MenuItem("Annuler le rendez-vous");
        cancel.setOnAction(event -> cancelAppointment(appointment));
        menu.getItems().addAll(details, cancel);
        card.setOnContextMenuRequested(event ->
                menu.show(card, event.getScreenX(), event.getScreenY()));
        return card;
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
        UiMotion.installHoverEffects(card);
        card.setOnMouseClicked(event -> {
            selectAppointment(appointment);
            if (event.getClickCount() > 1) openDetails(appointment);
        });
        ContextMenu menu = new ContextMenu();
        MenuItem cancel = new MenuItem("Annuler le rendez-vous");
        cancel.setOnAction(event -> cancelAppointment(appointment));
        menu.getItems().add(cancel);
        card.setOnContextMenuRequested(event ->
                menu.show(card, event.getScreenX(), event.getScreenY()));
        return card;
    }

    private void openCreateSlot(LocalDate date, LocalTime time) {
        openAppointmentDialog(null, date, time, doctorFilter.getValue());
    }

    private void openCreateSlot(LocalDate date, LocalTime time, Medecin doctor) {
        openAppointmentDialog(null, date, time, doctor);
    }

    private void openDetails(RendezVous appointment) {
        openAppointmentDialog(appointment, null, null);
    }

    private void openAppointmentDialog(
            RendezVous appointment, LocalDate date, LocalTime time) {
        openAppointmentDialog(appointment, date, time, doctorFilter.getValue());
    }

    private void openAppointmentDialog(
            RendezVous appointment, LocalDate date, LocalTime time, Medecin doctor) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController controller = loader.getController();
            if (appointment != null) controller.setRdv(appointment);
            else controller.setCreationSlot(date, time, doctor);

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

        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                calendarService.cancelAppointment(appointment.getId());
                try {
                    notificationService.appointmentCancelled(appointment.getId());
                    return false;
                } catch (SQLException notificationFailure) {
                    return true;
                }
            }
        };
        task.setOnSucceeded(event -> {
            refresh();
            if (task.getValue()) {
                messageLabel.setText(
                        "Rendez-vous annulé ; notification non disponible.");
            }
        });
        task.setOnFailed(event -> {
            refresh();
            messageLabel.setText("Impossible d'annuler le rendez-vous : "
                    + task.getException().getMessage());
        });
        new Thread(task, "calendar-cancel-appointment").start();
    }
}

package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.DoctorScheduleDAO;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.service.DoctorScheduleService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class DoctorScheduleDialogController {
    @FXML private Label titleLabel, doctorLabel, messageLabel;
    @FXML private ComboBox<String> dayBox, periodTypeBox, startBox, endBox, kindBox,
            exceptionStart, exceptionEnd;
    @FXML private DatePicker exceptionDate;
    @FXML private TextField reasonField;
    @FXML private TableView<DoctorSchedulePeriod> periodTable;
    @FXML private TableColumn<DoctorSchedulePeriod, String> colDay, colType, colStart, colEnd;
    @FXML private TableColumn<DoctorSchedulePeriod, Void> colPeriodActions;
    @FXML private TableView<DoctorUnavailability> exceptionTable;
    @FXML private TableColumn<DoctorUnavailability, String> colExceptionDate, colKind,
            colExceptionTime, colReason;
    @FXML private TableColumn<DoctorUnavailability, Void> colExceptionActions;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final DoctorScheduleService service = new DoctorScheduleService();
    private final DoctorScheduleDAO dao = new DoctorScheduleDAO();
    private Medecin doctor;

    @FXML
    private void initialize() {
        dayBox.setItems(FXCollections.observableArrayList(
                "1 - Lundi", "2 - Mardi", "3 - Mercredi", "4 - Jeudi",
                "5 - Vendredi", "6 - Samedi", "7 - Dimanche"));
        dayBox.setValue("1 - Lundi");
        periodTypeBox.setItems(FXCollections.observableArrayList("WORK", "BREAK"));
        periodTypeBox.setValue("WORK");
        kindBox.setItems(FXCollections.observableArrayList(
                "HOLIDAY", "DAY_OFF", "TEMPORARY", "BREAK"));
        kindBox.setValue("TEMPORARY");

        for (int hour = 6; hour <= 20; hour++) {
            String h1 = String.format("%02d:00", hour);
            String h2 = String.format("%02d:30", hour);
            startBox.getItems().add(h1);
            startBox.getItems().add(h2);
            endBox.getItems().add(h1);
            endBox.getItems().add(h2);
            exceptionStart.getItems().add(h1);
            exceptionStart.getItems().add(h2);
            exceptionEnd.getItems().add(h1);
            exceptionEnd.getItems().add(h2);
        }
        startBox.setValue("08:00");
        endBox.setValue("12:00");
        exceptionStart.setValue("00:00");
        exceptionEnd.setValue("23:59");

        colDay.setCellValueFactory(c ->
                new SimpleStringProperty(dayName(c.getValue().dayOfWeek())));
        colType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().periodType().name()));
        colStart.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().startTime().toString()));
        colEnd.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().endTime().toString()));
        colPeriodActions.setCellFactory(col -> new TableCell<>() {
            private final Button delete = new Button("Supprimer");
            {
                delete.getStyleClass().add("small-danger-button");
                delete.setOnAction(e -> {
                    try {
                        service.deletePeriod(getTableView().getItems().get(getIndex()).id());
                        refresh();
                    } catch (Exception ex) {
                        messageLabel.setText(ex.getMessage());
                    }
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : delete);
            }
        });

        colExceptionDate.setCellValueFactory(c ->
                new SimpleStringProperty(DATE_FMT.format(c.getValue().date())));
        colKind.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().kind().name()));
        colExceptionTime.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().startTime() + " - " + c.getValue().endTime()));
        colReason.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().reason() == null ? "" : c.getValue().reason()));
        colExceptionActions.setCellFactory(col -> new TableCell<>() {
            private final Button delete = new Button("Supprimer");
            {
                delete.getStyleClass().add("small-danger-button");
                delete.setOnAction(e -> {
                    try {
                        service.deleteUnavailability(
                                getTableView().getItems().get(getIndex()).id());
                        refresh();
                    } catch (Exception ex) {
                        messageLabel.setText(ex.getMessage());
                    }
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : delete);
            }
        });
    }

    public void setDoctor(Medecin doctor) {
        this.doctor = doctor;
        doctorLabel.setText("Dr. " + doctor.getNom() + " " + doctor.getPrenom()
                + " — " + doctor.getSpecialite());
        refresh();
    }

    private void refresh() {
        if (doctor == null) return;
        try {
            periodTable.setItems(FXCollections.observableArrayList(
                    service.getPeriods(doctor.getMatricule())));
            exceptionTable.setItems(FXCollections.observableArrayList(
                    service.getUnavailability(doctor.getMatricule())));
            messageLabel.setText("");
        } catch (SQLException e) {
            messageLabel.setText("Erreur de base de données : " + e.getMessage());
        }
    }

    @FXML
    private void onAddPeriod() {
        try {
            int day = Integer.parseInt(dayBox.getValue().substring(0, 1));
            DoctorSchedulePeriod period = new DoctorSchedulePeriod(
                    0,
                    doctor.getMatricule(),
                    day,
                    LocalTime.parse(startBox.getValue()),
                    LocalTime.parse(endBox.getValue()),
                    DoctorSchedulePeriod.PeriodType.valueOf(periodTypeBox.getValue()));
            service.savePeriod(period);
            refresh();
        } catch (Exception e) {
            messageLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void onAddException() {
        try {
            LocalDate date = exceptionDate.getValue();
            if (date == null) {
                messageLabel.setText("Sélectionnez une date.");
                return;
            }
            DoctorUnavailability unavailable = new DoctorUnavailability(
                    0,
                    doctor.getMatricule(),
                    date,
                    LocalTime.parse(exceptionStart.getValue()),
                    LocalTime.parse(exceptionEnd.getValue()),
                    DoctorUnavailability.Kind.valueOf(kindBox.getValue()),
                    reasonField.getText() == null ? null : reasonField.getText().trim());
            service.saveUnavailability(unavailable);
            refresh();
        } catch (Exception e) {
            messageLabel.setText(e.getMessage());
        }
    }

    private String dayName(int day) {
        return switch (day) {
            case 1 -> "Lundi";
            case 2 -> "Mardi";
            case 3 -> "Mercredi";
            case 4 -> "Jeudi";
            case 5 -> "Vendredi";
            case 6 -> "Samedi";
            default -> "Dimanche";
        };
    }

    @FXML
    private void onClose() {
        ((Stage) titleLabel.getScene().getWindow()).close();
    }
}

package com.cabinet.cabinet;

import com.cabinet.cabinet.model.DashboardStats;
import com.cabinet.cabinet.service.DashboardAnalyticsService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.time.LocalDate;
import java.util.Map;

public class DashboardController {
    @FXML private DatePicker fromPicker, toPicker;
    @FXML private Label messageLabel, patientsValue, doctorsValue, appointmentsValue,
            todayValue, upcomingValue, completedValue, cancelledValue;
    @FXML private ListView<String> statusList, doctorList, specialtyList, trendList;

    private final DashboardAnalyticsService service = new DashboardAnalyticsService();

    @FXML
    private void initialize() {
        fromPicker.setValue(LocalDate.now().minusDays(29));
        toPicker.setValue(LocalDate.now());
        refresh();
    }

    @FXML
    private void onRefresh() {
        refresh();
    }

    private void refresh() {
        LocalDate from = fromPicker.getValue();
        LocalDate to = toPicker.getValue();
        messageLabel.setText("");

        Task<DashboardStats> task = new Task<>() {
            @Override
            protected DashboardStats call() throws Exception {
                return service.getStats(from, to);
            }
        };
        task.setOnSucceeded(event -> render(task.getValue()));
        task.setOnFailed(event ->
                messageLabel.setText("Impossible de charger les statistiques."));
        new Thread(task, "dashboard-analytics").start();
    }

    private void render(DashboardStats stats) {
        patientsValue.setText(String.valueOf(stats.totalPatients()));
        doctorsValue.setText(String.valueOf(stats.totalDoctors()));
        appointmentsValue.setText(String.valueOf(stats.totalAppointments()));
        todayValue.setText(String.valueOf(stats.todayAppointments()));
        upcomingValue.setText(String.valueOf(stats.upcomingAppointments()));
        completedValue.setText(String.valueOf(stats.completedAppointments()));
        cancelledValue.setText(String.valueOf(stats.cancelledAppointments()));
        fill(statusList, stats.statusDistribution());
        fill(doctorList, stats.appointmentsByDoctor());
        fill(specialtyList, stats.appointmentsBySpecialty());
        fill(trendList, stats.patientRegistrationTrend());
    }

    private void fill(ListView<String> list, Map<String, Integer> values) {
        list.getItems().clear();
        if (values.isEmpty()) {
            list.getItems().add("Aucune donnée");
        } else {
            values.forEach((key, value) -> list.getItems().add(key + " — " + value));
        }
    }
}

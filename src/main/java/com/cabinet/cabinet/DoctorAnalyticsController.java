package com.cabinet.cabinet;

import com.cabinet.cabinet.model.DoctorAnalyticsSnapshot;
import com.cabinet.cabinet.model.DoctorPerformance;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.service.DoctorAnalyticsService;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

public class DoctorAnalyticsController {
    @FXML private DatePicker fromDate, toDate;
    @FXML private ComboBox<Medecin> doctorBox;
    @FXML private ComboBox<String> specialtyBox;
    @FXML private Label statusLabel, totalAppointmentsLabel,
            totalConsultationsLabel, completionLabel, doctorCountLabel;
    @FXML private TableView<DoctorPerformance> performanceTable;
    @FXML private TableColumn<DoctorPerformance, String> doctorColumn,
            specialtyColumn, totalColumn, completedColumn, cancelledColumn,
            pendingColumn, completionRateColumn, cancellationRateColumn,
            consultationsColumn, utilizationColumn;
    @FXML private BarChart<String, Number> doctorChart, specialtyChart, statusChart;
    @FXML private LineChart<String, Number> activityChart, registrationChart;

    private final DoctorAnalyticsService analyticsService = new DoctorAnalyticsService();

    @FXML
    private void initialize() {
        YearMonth current = YearMonth.now();
        fromDate.setValue(current.minusMonths(11).atDay(1));
        toDate.setValue(LocalDate.now());
        doctorBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Medecin doctor) {
                return doctor == null ? "Tous les médecins"
                        : doctor.getNom() + " " + doctor.getPrenom()
                        + " · " + doctor.getMatricule();
            }
            @Override public Medecin fromString(String value) { return null; }
        });
        setColumns();
        loadFilters();
    }

    @FXML
    private void onApplyFilters() {
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();
        if (from == null || to == null || from.isAfter(to)) {
            showError("Sélectionnez une période valide.");
            return;
        }
        Medecin selected = doctorBox.getValue();
        String doctorId = selected == null ? null : selected.getMatricule();
        String specialty = specialtyBox.getValue();
        if (specialty != null && specialty.equals("Toutes les spécialités")) {
            specialty = null;
        }
        String selectedSpecialty = specialty;
        statusLabel.setText("Calcul des indicateurs…");
        Task<DoctorAnalyticsSnapshot> task = new Task<>() {
            @Override
            protected DoctorAnalyticsSnapshot call() throws SQLException {
                return analyticsService.load(from, to, doctorId, selectedSpecialty);
            }
        };
        task.setOnSucceeded(event -> {
            render(task.getValue());
            statusLabel.setText("Statistiques actualisées");
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Analyse indisponible");
            showError(message(task.getException()));
        });
        start(task, "doctor-analytics-load");
    }

    private void loadFilters() {
        statusLabel.setText("Chargement des filtres…");
        Task<List<Medecin>> task = new Task<>() {
            @Override
            protected List<Medecin> call() throws SQLException {
                return analyticsService.listDoctors();
            }
        };
        task.setOnSucceeded(event -> {
            doctorBox.getItems().clear();
            doctorBox.getItems().add(null);
            doctorBox.getItems().addAll(task.getValue());
            doctorBox.setValue(null);
            java.util.List<String> specialties = task.getValue().stream()
                    .map(Medecin::getSpecialite).filter(value -> value != null && !value.isBlank())
                    .distinct().sorted().toList();
            specialtyBox.getItems().setAll("Toutes les spécialités");
            specialtyBox.getItems().addAll(specialties);
            specialtyBox.setValue("Toutes les spécialités");
            onApplyFilters();
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Chargement impossible");
            showError(message(task.getException()));
        });
        start(task, "doctor-analytics-filters");
    }

    private void setColumns() {
        doctorColumn.setCellValueFactory(cell ->
                new javafx.beans.property.SimpleStringProperty(cell.getValue().doctorName()));
        specialtyColumn.setCellValueFactory(cell ->
                new javafx.beans.property.SimpleStringProperty(cell.getValue().specialty()));
        totalColumn.setCellValueFactory(cell -> value(cell.getValue().totalAppointments()));
        completedColumn.setCellValueFactory(cell -> value(cell.getValue().completedAppointments()));
        cancelledColumn.setCellValueFactory(cell -> value(cell.getValue().cancelledAppointments()));
        pendingColumn.setCellValueFactory(cell -> value(cell.getValue().pendingAppointments()));
        completionRateColumn.setCellValueFactory(cell ->
                percent(cell.getValue().completionRate()));
        cancellationRateColumn.setCellValueFactory(cell ->
                percent(cell.getValue().cancellationRate()));
        consultationsColumn.setCellValueFactory(cell -> value(cell.getValue().consultationCount()));
        utilizationColumn.setCellValueFactory(cell -> cell.getValue().scheduleUtilization() == null
                ? new javafx.beans.property.SimpleStringProperty("Non configuré")
                : percent(cell.getValue().scheduleUtilization()));
        performanceTable.setPlaceholder(new Label("Aucune donnée sur cette période."));
    }

    private javafx.beans.property.SimpleStringProperty value(long number) {
        return new javafx.beans.property.SimpleStringProperty(Long.toString(number));
    }

    private javafx.beans.property.SimpleStringProperty percent(double number) {
        return new javafx.beans.property.SimpleStringProperty(
                String.format(java.util.Locale.FRANCE, "%.1f %%", number));
    }

    private void render(DoctorAnalyticsSnapshot snapshot) {
        performanceTable.setItems(FXCollections.observableArrayList(snapshot.doctors()));
        long appointments = snapshot.doctors().stream()
                .mapToLong(DoctorPerformance::totalAppointments).sum();
        long consultations = snapshot.doctors().stream()
                .mapToLong(DoctorPerformance::consultationCount).sum();
        long completed = snapshot.doctors().stream()
                .mapToLong(DoctorPerformance::completedAppointments).sum();
        totalAppointmentsLabel.setText(Long.toString(appointments));
        totalConsultationsLabel.setText(Long.toString(consultations));
        doctorCountLabel.setText(Integer.toString(snapshot.doctors().size()));
        completionLabel.setText(String.format(java.util.Locale.FRANCE, "%.1f %%",
                appointments == 0 ? 0 : completed * 100.0 / appointments));
        renderBar(doctorChart, snapshot.doctors().stream().collect(
                java.util.stream.Collectors.toMap(DoctorPerformance::doctorName,
                        DoctorPerformance::totalAppointments, (a, b) -> a,
                        java.util.LinkedHashMap::new)), "Rendez-vous");
        renderBar(specialtyChart, snapshot.appointmentsBySpecialty(), "Rendez-vous");
        renderBar(statusChart, snapshot.appointmentsByStatus(), "Rendez-vous");
        renderLine(activityChart, snapshot.appointmentsByMonth(), "Rendez-vous / mois");
        renderLine(registrationChart, snapshot.patientRegistrationsByMonth(),
                "Patients inscrits / mois");
    }

    private void renderBar(
            BarChart<String, Number> chart, Map<String, Long> data, String seriesName) {
        chart.getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(seriesName);
        data.forEach((key, value) -> series.getData().add(
                new XYChart.Data<>(key == null ? "Non renseignée" : key, value)));
        chart.getData().add(series);
    }

    private void renderLine(
            LineChart<String, Number> chart, Map<String, Long> data, String seriesName) {
        chart.getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(seriesName);
        data.forEach((key, value) -> series.getData().add(new XYChart.Data<>(key, value)));
        chart.getData().add(series);
        if (chart.getXAxis() instanceof CategoryAxis axis) axis.setLabel("Mois");
    }

    private String message(Throwable error) {
        return error == null || error.getMessage() == null
                ? "Une erreur inattendue s'est produite." : error.getMessage();
    }

    private void start(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Statistiques médecins");
        alert.showAndWait();
    }
}

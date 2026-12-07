package com.cabinet.cabinet;

import com.cabinet.cabinet.model.AuditEntry;
import com.cabinet.cabinet.service.AuditService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class AuditController {
    @FXML private TextField usernameFilter;
    @FXML private ComboBox<String> actionFilter, entityFilter;
    @FXML private DatePicker fromFilter, toFilter;
    @FXML private TableView<AuditEntry> table;
    @FXML private TableColumn<AuditEntry, String> colDate, colUsername,
            colAction, colEntity, colEntityId;
    @FXML private Label pageLabel, statusLabel;
    @FXML private Button previousButton, nextButton;

    private final AuditService service = new AuditService();
    private int page;
    private long total;
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @FXML
    private void initialize() {
        actionFilter.setItems(FXCollections.observableArrayList(
                "", "LOGIN", "LOGIN_FAILED", "LOGOUT", "CREATE", "UPDATE",
                "DELETE", "CANCEL", "ISSUE", "AMEND", "EXPORT",
                "DOCTOR_REASSIGN"));
        entityFilter.setItems(FXCollections.observableArrayList(
                "", "SESSION", "PATIENT", "DOCTOR", "APPOINTMENT", "CONSULTATION",
                "MEDICAL_RECORD", "PRESCRIPTION", "USER"));
        actionFilter.setValue("");
        entityFilter.setValue("");
        colDate.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().createdAt().format(DATE_TIME)));
        colUsername.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().username()));
        colAction.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().actionType()));
        colEntity.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().entityType()));
        colEntityId.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().entityId() == null
                        ? "—" : cell.getValue().entityId()));
        table.setItems(FXCollections.observableArrayList());
        table.setPlaceholder(new Label("Aucune activité pour ces filtres."));
        table.setRowFactory(view -> {
            javafx.scene.control.TableRow<AuditEntry> row =
                    new javafx.scene.control.TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showDetails(row.getItem());
            });
            return row;
        });
        loadPage();
    }

    @FXML
    private void onSearch() {
        page = 0;
        loadPage();
    }

    @FXML
    private void onPrevious() {
        if (page > 0) {
            page--;
            loadPage();
        }
    }

    @FXML
    private void onNext() {
        if ((long) (page + 1) * AuditService.PAGE_SIZE < total) {
            page++;
            loadPage();
        }
    }

    @FXML
    private void onDetails() {
        AuditEntry selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) showDetails(selected);
    }

    private void loadPage() {
        statusLabel.setText("Chargement…");
        Task<AuditPage> task = new Task<>() {
            @Override
            protected AuditPage call() throws SQLException {
                LocalDate from = fromFilter.getValue();
                LocalDate to = toFilter.getValue();
                String username = usernameFilter.getText();
                String action = actionFilter.getValue();
                String entity = entityFilter.getValue();
                return new AuditPage(
                        service.search(username, action, entity, from, to, page),
                        service.count(username, action, entity, from, to));
            }
        };
        task.setOnSucceeded(event -> {
            AuditPage result = task.getValue();
            total = result.total();
            table.setItems(FXCollections.observableArrayList(result.entries()));
            int pages = Math.max(1,
                    (int) Math.ceil((double) total / AuditService.PAGE_SIZE));
            pageLabel.setText("Page " + (page + 1) + " / " + pages
                    + " · " + total + " entrée(s)");
            previousButton.setDisable(page == 0);
            nextButton.setDisable((long) (page + 1) * AuditService.PAGE_SIZE >= total);
            statusLabel.setText("Journal actualisé");
        });
        task.setOnFailed(event -> {
            statusLabel.setText("Chargement impossible");
            showError(task.getException());
        });
        Thread thread = new Thread(task, "audit-history");
        thread.setDaemon(true);
        thread.start();
    }

    private void showDetails(AuditEntry entry) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION,
                "Horodatage : " + entry.createdAt().format(DATE_TIME)
                        + "\nUtilisateur : " + entry.username()
                        + "\nAction : " + entry.actionType()
                        + "\nEntité : " + entry.entityType()
                        + "\nIdentifiant : "
                        + (entry.entityId() == null ? "—" : entry.entityId())
                        + "\n\nDétails :\n"
                        + (entry.details() == null ? "Aucun détail" : entry.details()),
                ButtonType.OK);
        alert.setHeaderText("Détail du journal d'audit");
        alert.showAndWait();
    }

    private void showError(Throwable failure) {
        String message = failure == null || failure.getMessage() == null
                ? "Une erreur inattendue s'est produite." : failure.getMessage();
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Journal d'audit indisponible");
        alert.showAndWait();
    }

    private record AuditPage(List<AuditEntry> entries, long total) {}
}

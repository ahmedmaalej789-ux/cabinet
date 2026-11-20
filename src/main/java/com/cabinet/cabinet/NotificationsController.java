package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.NotificationRecord;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.service.NotificationService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;

public class NotificationsController {
    @FXML private Label unreadLabel, messageLabel;
    @FXML private TableView<NotificationRecord> table;
    @FXML private TableColumn<NotificationRecord, String> colDate, colTitle,
            colMessage, colStatus;
    @FXML private TableColumn<NotificationRecord, Void> colActions;

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final NotificationService service = new NotificationService();

    @FXML
    private void initialize() {
        colDate.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().createdAt() == null ? "" :
                        FORMAT.format(c.getValue().createdAt())));
        colTitle.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().title()));
        colMessage.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().message()));
        colStatus.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().read() ? "Lu" : "Non lu"));

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button read = new Button("Marquer lu");
            private final Button open = new Button("Ouvrir");
            private final HBox box = new HBox(6, read, open);
            {
                read.getStyleClass().add("small-button");
                open.getStyleClass().add("small-button");
                read.setOnAction(e -> markRead(getTableView().getItems().get(getIndex())));
                open.setOnAction(e -> openAppointment(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    NotificationRecord record =
                            getTableView().getItems().get(getIndex());
                    open.setDisable(record.relatedAppointmentId() == null);
                    setGraphic(box);
                }
            }
        });
        refresh();
    }

    @FXML
    private void onRefresh() {
        refresh();
    }

    @FXML
    private void onMarkAllRead() {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                service.markAllRead();
                return null;
            }
        };
        task.setOnSucceeded(event -> refresh());
        task.setOnFailed(event ->
                messageLabel.setText("Impossible de marquer les notifications."));
        new Thread(task, "notifications-mark-all").start();
    }

    private void markRead(NotificationRecord record) {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                service.markRead(record.id());
                return null;
            }
        };
        task.setOnSucceeded(event -> refresh());
        task.setOnFailed(event ->
                messageLabel.setText("Impossible de marquer la notification."));
        new Thread(task, "notification-mark-read").start();
    }

    private void refresh() {
        Task<java.util.List<NotificationRecord>> task = new Task<>() {
            @Override
            protected java.util.List<NotificationRecord> call() throws Exception {
                return service.getNotifications();
            }
        };
        task.setOnSucceeded(event -> {
            table.setItems(
                    javafx.collections.FXCollections.observableArrayList(task.getValue()));
            refreshUnread();
        });
        task.setOnFailed(event ->
                messageLabel.setText("Impossible de charger les notifications."));
        new Thread(task, "notifications-load").start();
    }

    private void refreshUnread() {
        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                return service.unreadCount();
            }
        };
        task.setOnSucceeded(event ->
                unreadLabel.setText(task.getValue() + " notification(s) non lue(s)"));
        new Thread(task, "notifications-unread").start();
    }

    private void openAppointment(NotificationRecord record) {
        if (record.relatedAppointmentId() == null) return;
        try {
            RendezVous appointment = new RendezVousDAO()
                    .findById(record.relatedAppointmentId());
            if (appointment == null) {
                messageLabel.setText("Rendez-vous introuvable.");
                return;
            }
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController controller = loader.getController();
            controller.setRdv(appointment);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Détails du rendez-vous");
            dialog.setScene(scene);
            dialog.showAndWait();
        } catch (IOException | SQLException e) {
            messageLabel.setText("Impossible d'ouvrir le rendez-vous.");
        }
    }
}

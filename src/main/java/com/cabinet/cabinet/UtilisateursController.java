package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.UserSession;
import com.cabinet.cabinet.service.UtilisateurService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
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
import java.util.List;

public class UtilisateursController {
    @FXML private TextField searchField;
    @FXML private TableView<Utilisateur> table;
    @FXML private TableColumn<Utilisateur, String> colUsername, colNom, colRole, colDoctor;
    @FXML private TableColumn<Utilisateur, Void> colActions;

    private final UtilisateurService service = new UtilisateurService();
    private final ObservableList<Utilisateur> all = FXCollections.observableArrayList();
    private final FilteredList<Utilisateur> filtered = new FilteredList<>(all, user -> true);
    private boolean loading;

    @FXML
    private void initialize() {
        colUsername.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().getUsername()));
        colNom.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().getNomComplet()));
        colRole.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().getRole().getLabel()));
        colDoctor.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().isDoctor()
                        ? cell.getValue().getMedecinDisplay() : "—"));

        colRole.setCellFactory(column -> new TableCell<>() {
            private final Label badge = new Label();
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                if (empty || text == null) {
                    setGraphic(null);
                    return;
                }
                badge.setText(text);
                String styleClass = switch (text) {
                    case "Administrateur" -> "badge-admin";
                    case "Médecin" -> "badge-doctor";
                    default -> "badge-secretary";
                };
                badge.getStyleClass().setAll("badge", styleClass);
                setGraphic(badge);
            }
        });

        colActions.setCellFactory(column -> new TableCell<>() {
            private final Button edit = new Button("Modifier");
            private final Button delete = new Button("Supprimer");
            private final HBox buttons = new HBox(8, edit, delete);
            {
                edit.getStyleClass().add("small-button");
                delete.getStyleClass().add("small-danger-button");
                edit.setOnAction(event ->
                        openDialog(getTableView().getItems().get(getIndex())));
                delete.setOnAction(event ->
                        delete(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }
                Utilisateur user = getTableView().getItems().get(getIndex());
                Utilisateur current = UserSession.getInstance().getCurrentUser();
                boolean ownAccount = current != null && current.getId() == user.getId();
                delete.setDisable(ownAccount);
                delete.setTooltip(new Tooltip(ownAccount
                        ? "Vous ne pouvez pas supprimer votre propre compte."
                        : "Supprimer ce compte"));
                setGraphic(buttons);
            }
        });

        SortedList<Utilisateur> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.setPlaceholder(new Label("Aucun compte ne correspond à la recherche."));
        searchField.textProperty().addListener((observable, oldValue, value) -> {
            String keyword = value == null ? "" : value.trim().toLowerCase();
            filtered.setPredicate(user -> keyword.isEmpty()
                    || user.getUsername().toLowerCase().contains(keyword)
                    || user.getNomComplet().toLowerCase().contains(keyword)
                    || user.getRole().getLabel().toLowerCase().contains(keyword)
                    || user.getMedecinDisplay().toLowerCase().contains(keyword));
        });
        loadData();
    }

    private void loadData() {
        if (loading) return;
        loading = true;
        Task<List<Utilisateur>> task = new Task<>() {
            @Override
            protected List<Utilisateur> call() throws SQLException {
                return service.listUsers();
            }
        };
        task.setOnSucceeded(event -> {
            loading = false;
            all.setAll(task.getValue());
        });
        task.setOnFailed(event -> {
            loading = false;
            Throwable failure = task.getException();
            showError(failure == null || failure.getMessage() == null
                    ? "Impossible de charger les comptes utilisateur."
                    : "Impossible de charger les comptes : " + failure.getMessage());
        });
        Thread worker = new Thread(task, "user-list-load");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void onAjouter() {
        openDialog(null);
    }

    private void openDialog(Utilisateur user) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    HelloApplication.class.getResource("utilisateur-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            UtilisateurDialogController controller = loader.getController();
            if (user != null) controller.setUtilisateur(user);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(user == null ? "Nouvel utilisateur" : "Modifier l'utilisateur");
            dialog.setResizable(true);
            dialog.setMinWidth(420);
            dialog.setMinHeight(500);
            dialog.setScene(scene);
            dialog.showAndWait();
            if (controller.isSaved()) loadData();
        } catch (IOException exception) {
            exception.printStackTrace();
            showError("Impossible d'ouvrir la fenêtre : " + exception.getMessage());
        }
    }

    private void delete(Utilisateur user) {
        Utilisateur current = UserSession.getInstance().getCurrentUser();
        if (current != null && current.getId() == user.getId()) {
            showError("Vous ne pouvez pas supprimer votre propre compte.");
            return;
        }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer définitivement le compte « " + user.getUsername() + " » ?",
                ButtonType.YES, ButtonType.NO);
        confirmation.setHeaderText("Confirmer la suppression");
        if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws SQLException {
                service.deleteUser(user);
                return null;
            }
        };
        task.setOnSucceeded(event -> loadData());
        task.setOnFailed(event -> {
            Throwable failure = task.getException();
            showError(failure == null || failure.getMessage() == null
                    ? "Impossible de supprimer ce compte."
                    : failure.getMessage());
        });
        Thread worker = new Thread(task, "user-account-delete");
        worker.setDaemon(true);
        worker.start();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}

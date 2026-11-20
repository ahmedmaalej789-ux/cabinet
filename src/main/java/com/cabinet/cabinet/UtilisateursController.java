package com.cabinet.cabinet;

import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.UtilisateurService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.SQLException;

public class UtilisateursController {
    @FXML private TextField searchField;
    @FXML private TableView<Utilisateur> table;
    @FXML private TableColumn<Utilisateur, String> colUsername, colNom, colRole;
    @FXML private TableColumn<Utilisateur, Void> colActions;

    private final UtilisateurService service = new UtilisateurService();
    private final ObservableList<Utilisateur> all = FXCollections.observableArrayList();
    private final FilteredList<Utilisateur> filtered = new FilteredList<>(all, u -> true);

    @FXML
    private void initialize() {
        colUsername.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getUsername()));
        colNom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNomComplet()));
        colRole.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRole().getLabel()));

        colRole.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                if (empty || text == null) {
                    setGraphic(null);
                    return;
                }
                boolean admin = Role.ADMIN.getLabel().equals(text);
                badge.setText(text);
                badge.getStyleClass().setAll("badge", admin ? "badge-admin" : "badge-secretary");
                setGraphic(badge);
            }
        });

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button edit = new Button("Modifier");
            private final Button del = new Button("Supprimer");
            private final HBox box = new HBox(8, edit, del);
            {
                edit.getStyleClass().add("small-button");
                del.getStyleClass().add("small-danger-button");
                edit.setOnAction(e -> openDialog(getTableView().getItems().get(getIndex())));
                del.setOnAction(e -> delete(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        SortedList<Utilisateur> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.setPlaceholder(new Label("Aucun utilisateur"));

        searchField.textProperty().addListener((obs, old, val) -> {
            String k = val == null ? "" : val.trim().toLowerCase();
            filtered.setPredicate(u -> k.isEmpty()
                    || u.getUsername().toLowerCase().contains(k)
                    || u.getNomComplet().toLowerCase().contains(k)
                    || u.getRole().getLabel().toLowerCase().contains(k));
        });

        loadData();
    }

    private void loadData() {
        try {
            all.setAll(service.listUsers());
        } catch (SQLException e) {
            e.printStackTrace();
            showError("Erreur de base de données : " + e.getMessage());
        } catch (RuntimeException e) {
            showError(e.getMessage());
        }
    }

    @FXML private void onAjouter() { openDialog(null); }

    private void openDialog(Utilisateur u) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("utilisateur-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            UtilisateurDialogController ctrl = loader.getController();
            if (u != null) ctrl.setUtilisateur(u);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(u == null ? "Nouvel utilisateur" : "Modifier l'utilisateur");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (ctrl.isSaved()) loadData();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Impossible d'ouvrir la fenêtre : " + e.getMessage());
        }
    }

    private void delete(Utilisateur u) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer le compte « " + u.getUsername() + " » ?", ButtonType.YES, ButtonType.NO);
        a.setHeaderText(null);
        if (a.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        try {
            service.deleteUser(u);
            loadData();
        } catch (SQLException e) {
            e.printStackTrace();
            showError("Erreur de base de données : " + e.getMessage());
        } catch (RuntimeException e) {
            showError(e.getMessage());
        }
    }

    private void showError(String message) {
        Alert a = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        a.setHeaderText(null);
        a.showAndWait();
    }
}

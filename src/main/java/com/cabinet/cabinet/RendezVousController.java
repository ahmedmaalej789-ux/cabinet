package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.RendezVous;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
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

public class RendezVousController {
    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterBox;
    @FXML private TableView<RendezVous> table;
    @FXML private TableColumn<RendezVous, String> colDate, colHeure, colMedecin,
            colSpecialite, colPatient, colTelephone, colStatut;
    @FXML private TableColumn<RendezVous, Void> colActions;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private final RendezVousDAO dao = new RendezVousDAO();
    private final ObservableList<RendezVous> data = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        colDate.setCellValueFactory(c -> new SimpleStringProperty(DATE.format(c.getValue().getDateHeure())));
        colHeure.setCellValueFactory(c -> new SimpleStringProperty(HEURE.format(c.getValue().getDateHeure())));
        colMedecin.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMedecinNom()));
        colSpecialite.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSpecialite()));
        colPatient.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPatientNom()));
        colTelephone.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTelephonePatient()));
        colStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatut()));

        // Colored status badge
        colStatut.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                if (empty || statut == null) {
                    setGraphic(null);
                } else {
                    String css = switch (statut) {
                        case "Effectué" -> "badge-effectue";
                        case "Annulé"   -> "badge-annule";
                        default         -> "badge-planifie";
                    };
                    badge.setText(statut);
                    badge.getStyleClass().setAll("badge", css);
                    setGraphic(badge);
                }
            }
        });

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button edit = new Button("Modifier");
            private final HBox box = new HBox(8, edit);
            {
                edit.getStyleClass().add("small-button");
                edit.setOnAction(e -> openDialog(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        filterBox.setItems(FXCollections.observableArrayList("En cours", "Effectués", "Annulés", "Tous"));
        filterBox.setValue("En cours");
        filterBox.valueProperty().addListener((obs, old, val) -> loadData());

        table.setPlaceholder(new Label("Aucun rendez-vous trouvé"));
        table.setItems(data);
        searchField.textProperty().addListener((obs, old, val) -> loadData());
        loadData();
    }

    private String statutFilter() {
        return switch (filterBox.getValue()) {
            case "En cours" -> "Planifié";
            case "Effectués" -> "Effectué";
            case "Annulés" -> "Annulé";
            default -> null;   // Tous
        };
    }

    private void loadData() {
        try {
            data.setAll(dao.find(statutFilter(), searchField.getText()));
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @FXML private void onAjouter() { openDialog(null); }

    // null = new appointment, a RendezVous = edit
    private void openDialog(RendezVous r) {
        try {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("rdv-dialog.fxml"));
            Scene scene = new Scene(loader.load());
            RdvDialogController ctrl = loader.getController();
            if (r != null) ctrl.setRdv(r);

            Stage dialog = new Stage();
            dialog.initOwner(table.getScene().getWindow());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(r == null ? "Nouveau rendez-vous" : "Modifier le rendez-vous");
            dialog.setResizable(false);
            dialog.setScene(scene);
            dialog.showAndWait();

            if (ctrl.isSaved()) loadData();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
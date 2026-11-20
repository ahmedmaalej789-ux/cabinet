package com.cabinet.cabinet;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.io.IOException;

public class MainController {
    @FXML private StackPane contentArea;
    @FXML private Button btnMedecins, btnPatients, btnRdv;

    @FXML
    private void initialize() {
        showMedecins();
    }

    @FXML private void showMedecins() { loadPage("medecins-view.fxml", btnMedecins); }
    @FXML private void showPatients() { loadPage("patients-view.fxml", btnPatients); }
    @FXML private void showRdv() { loadPage("rdv-view.fxml", btnRdv); }

    private void loadPage(String fxml, Button active) {
        try {
            Node page = new FXMLLoader(HelloApplication.class.getResource(fxml)).load();
            setPage(page, active);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void placeholder(String title, Button active) {
        Label l = new Label(title);
        l.getStyleClass().add("page-title");
        StackPane.setAlignment(l, Pos.TOP_LEFT);
        setPage(l, active);
    }

    private void setPage(Node node, Button active) {
        contentArea.getChildren().setAll(node);
        for (Button b : new Button[]{btnMedecins, btnPatients, btnRdv}) {
            b.getStyleClass().remove("nav-active");
        }
        active.getStyleClass().add("nav-active");
    }

    @FXML
    private void onLogout() throws IOException {
        FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("login-view.fxml"));
        Stage stage = (Stage) contentArea.getScene().getWindow();
        stage.setScene(new Scene(loader.load(), 960, 600));
    }
}
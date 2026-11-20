package com.cabinet.cabinet;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import com.cabinet.cabinet.migration.DatabaseMigrationRunner;
import com.cabinet.cabinet.migration.MigrationException;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

import java.io.IOException;
import java.sql.SQLException;
import com.cabinet.cabinet.service.NotificationService;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        MigrationException migrationFailure = null;
        try {
            new DatabaseMigrationRunner().run();
        } catch (MigrationException e) {
            migrationFailure = e;
        } catch (SQLException e) {
            migrationFailure = new MigrationException(
                    "Impossible d'executer les migrations de base de donnees", e);
        }

        FXMLLoader fxmlLoader = new FXMLLoader(HelloApplication.class.getResource("login-view.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 960, 600);
        stage.setTitle("Cabinet Médical");
        stage.setScene(scene);
        stage.show();
        new Thread(() -> {
            try {
                new NotificationService().generateReminders();
            } catch (SQLException ignored) {
            }
        }, "startup-reminder-generation").start();
        if (migrationFailure != null) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    migrationFailure.getMessage(),
                    ButtonType.OK);
            alert.setTitle("Echec des migrations");
            alert.setHeaderText("La base de donnees n'a pas ete validee");
            alert.show();
        }
    }
}

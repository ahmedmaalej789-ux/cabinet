package com.cabinet.cabinet;

import com.cabinet.cabinet.dao.UtilisateurDAO;
import com.cabinet.cabinet.model.Utilisateur;
import com.cabinet.cabinet.service.ThemeManager;
import com.cabinet.cabinet.service.UserSession;
import com.cabinet.cabinet.util.UiMotion;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

public class LoginController {
    @FXML private StackPane medicalOrbit;
    @FXML private VBox loginAside, loginForm;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    @FXML
    private void initialize() {
        ThemeManager.getInstance(); // starts the app-wide theme handling
        createMedicalOrbit();
        UiMotion.revealInSequence(loginAside, loginForm);
        UiMotion.installHoverEffects(loginButton);
    }

    private void createMedicalOrbit() {
        Circle halo = new Circle(27);
        halo.getStyleClass().add("orbit-halo");

        Circle outerRing = new Circle(51);
        outerRing.setFill(Color.TRANSPARENT);
        outerRing.getStyleClass().add("orbit-ring");

        Circle innerRing = new Circle(38);
        innerRing.setFill(Color.TRANSPARENT);
        innerRing.getStyleClass().add("orbit-ring-inner");

        StackPane core = new StackPane();
        Circle coreShape = new Circle(24);
        coreShape.getStyleClass().add("orbit-core");
        Label mark = new Label("✚");
        mark.getStyleClass().add("orbit-mark");
        core.getChildren().addAll(coreShape, mark);

        Pane orbit = new Pane();
        orbit.setMinSize(112, 112);
        orbit.setPrefSize(112, 112);
        orbit.setMaxSize(112, 112);
        Circle orbitDot = new Circle(4);
        orbitDot.setCenterX(56);
        orbitDot.setCenterY(5);
        orbitDot.getStyleClass().add("orbit-dot");
        Circle orbitDotSmall = new Circle(2.5);
        orbitDotSmall.setCenterX(105);
        orbitDotSmall.setCenterY(75);
        orbitDotSmall.getStyleClass().add("orbit-dot-small");
        orbit.getChildren().addAll(orbitDot, orbitDotSmall);

        SVGPath pulseLine = new SVGPath();
        pulseLine.setContent("M 7 66 H 38 L 47 48 L 57 81 L 69 37 L 81 66 H 130");
        pulseLine.setFill(Color.TRANSPARENT);
        pulseLine.getStyleClass().add("orbit-pulse-line");
        pulseLine.getStrokeDashArray().setAll(9.0, 7.0);
        medicalOrbit.getChildren().setAll(halo, outerRing, innerRing, pulseLine, orbit, core);

        ScaleTransition breathe = new ScaleTransition(Duration.millis(1900), halo);
        breathe.setFromX(0.88);
        breathe.setFromY(0.88);
        breathe.setToX(1.12);
        breathe.setToY(1.12);
        breathe.setAutoReverse(true);
        breathe.setCycleCount(Timeline.INDEFINITE);
        breathe.setInterpolator(Interpolator.EASE_BOTH);
        breathe.play();

        FadeTransition haloFade = new FadeTransition(Duration.millis(1900), halo);
        haloFade.setFromValue(0.20);
        haloFade.setToValue(0.42);
        haloFade.setAutoReverse(true);
        haloFade.setCycleCount(Timeline.INDEFINITE);
        haloFade.play();

        RotateTransition orbitSpin = new RotateTransition(Duration.seconds(18), orbit);
        orbitSpin.setByAngle(360);
        orbitSpin.setCycleCount(Timeline.INDEFINITE);
        orbitSpin.setInterpolator(Interpolator.LINEAR);
        orbitSpin.play();

        javafx.animation.TranslateTransition pulse = new javafx.animation.TranslateTransition(
                Duration.millis(900), pulseLine);
        pulse.setFromX(0);
        pulse.setToX(-12);
        pulse.setCycleCount(Timeline.INDEFINITE);
        pulse.setInterpolator(Interpolator.LINEAR);
        pulse.play();
    }

    @FXML
    private void onLogin() {
        String u = usernameField.getText().trim();
        String p = passwordField.getText();

        if (u.isEmpty() || p.isEmpty()) {
            showLoginError("Veuillez remplir tous les champs.");
            return;
        }

        try {
            Optional<Utilisateur> user = utilisateurDAO.authenticateUser(u, p);
            if (user.isPresent()) {
                UserSession.getInstance().login(user.get());
                errorLabel.setVisible(false);
                try {
                    FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("main-view.fxml"));
                    Stage stage = (Stage) usernameField.getScene().getWindow();
                    stage.setScene(new Scene(loader.load(), 1180, 740));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            } else {
                showLoginError("Identifiants incorrects.");
            }
        } catch (SQLException e) {
            showLoginError("Erreur de connexion à la base de données.");
            e.printStackTrace();
        }
    }

    private void showLoginError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        UiMotion.fadeIn(errorLabel);
        UiMotion.shake(loginForm);
    }
}
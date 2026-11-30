package com.cabinet.cabinet.util;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

public final class UiMotion {
    private static final String HOVER_INSTALLED = "ui-motion-hover-installed";
    private static final String ENTER_INSTALLED = "ui-motion-enter-installed";

    private UiMotion() {
    }

    public static void revealPage(Node page) {
        if (page == null) return;

        FadeTransition pageFade = new FadeTransition(Duration.millis(230), page);
        pageFade.setFromValue(0);
        pageFade.setToValue(1);
        pageFade.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition pageSlide = new TranslateTransition(Duration.millis(280), page);
        pageSlide.setFromY(8);
        pageSlide.setToY(0);
        pageSlide.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition pageScale = new ScaleTransition(Duration.millis(280), page);
        pageScale.setFromX(0.99);
        pageScale.setFromY(0.99);
        pageScale.setToX(1);
        pageScale.setToY(1);
        pageScale.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(pageFade, pageSlide, pageScale).play();

        List<Node> revealNodes = new ArrayList<>();
        collectRevealNodes(page, revealNodes);
        for (int i = 0; i < revealNodes.size(); i++) {
            animateEntrance(revealNodes.get(i), Math.min(i * 42L, 300L));
        }
        installHoverEffects(page);
    }

    public static void reveal(Node node) {
        if (node == null) return;
        animateEntrance(node, 0);
        installHoverEffect(node);
    }

    public static void revealInSequence(Node... nodes) {
        if (nodes == null) return;
        for (int i = 0; i < nodes.length; i++) {
            animateEntrance(nodes[i], i * 95L);
        }
    }

    public static void shake(Node node) {
        if (node == null) return;
        Timeline shake = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(node.translateXProperty(), 0)),
                new KeyFrame(Duration.millis(45), new KeyValue(node.translateXProperty(), -8)),
                new KeyFrame(Duration.millis(90), new KeyValue(node.translateXProperty(), 7)),
                new KeyFrame(Duration.millis(135), new KeyValue(node.translateXProperty(), -5)),
                new KeyFrame(Duration.millis(180), new KeyValue(node.translateXProperty(), 3)),
                new KeyFrame(Duration.millis(225), new KeyValue(node.translateXProperty(), 0))
        );
        shake.play();
    }

    public static void fadeIn(Node node) {
        if (node == null) return;
        node.setOpacity(0);
        FadeTransition fade = new FadeTransition(Duration.millis(180), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);
        fade.play();
    }

    public static void selectNavigationButton(Button button) {
        if (button == null) return;
        ScaleTransition pop = new ScaleTransition(Duration.millis(170), button);
        pop.setFromX(0.94);
        pop.setFromY(0.94);
        pop.setToX(1);
        pop.setToY(1);
        pop.setInterpolator(Interpolator.EASE_OUT);
        pop.play();
    }

    public static void installHoverEffects(Node root) {
        if (root == null) return;
        if (root instanceof Button || hasAnyClass(root,
                "stat-card", "panel", "table-card", "calendar-day",
                "calendar-appointment", "pulse-appointment", "user-chip", "rail-brand")) {
            installHoverEffect(root);
        }
        if (root instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                installHoverEffects(child);
            }
        }
    }

    private static void collectRevealNodes(Node node, List<Node> result) {
        if (node == null) return;
        if (hasAnyClass(node, "stat-card", "panel", "table-card",
                "card", "calendar-day")) {
            result.add(node);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectRevealNodes(child, result);
            }
        }
    }

    private static void animateEntrance(Node node, long delayMillis) {
        if (Boolean.TRUE.equals(node.getProperties().get(ENTER_INSTALLED))) return;
        node.getProperties().put(ENTER_INSTALLED, Boolean.TRUE);

        node.setOpacity(0);
        node.setTranslateY(10);
        node.setScaleX(0.985);
        node.setScaleY(0.985);
        FadeTransition fade = new FadeTransition(Duration.millis(260), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition slide = new TranslateTransition(Duration.millis(300), node);
        slide.setFromY(10);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition scale = new ScaleTransition(Duration.millis(300), node);
        scale.setFromX(0.985);
        scale.setFromY(0.985);
        scale.setToX(1);
        scale.setToY(1);
        scale.setInterpolator(Interpolator.EASE_OUT);

        javafx.animation.PauseTransition delay =
                new javafx.animation.PauseTransition(Duration.millis(delayMillis));
        delay.setOnFinished(event -> new ParallelTransition(fade, slide, scale).play());
        delay.play();
    }

    private static void installHoverEffect(Node node) {
        if (Boolean.TRUE.equals(node.getProperties().get(HOVER_INSTALLED))) return;
        node.getProperties().put(HOVER_INSTALLED, Boolean.TRUE);

        node.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> {
            ScaleTransition scale = new ScaleTransition(Duration.millis(130), node);
            scale.setToX(1.025);
            scale.setToY(1.025);
            scale.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
            scale.play();

            if (!(node instanceof Button)) {
                TranslateTransition lift = new TranslateTransition(Duration.millis(150), node);
                lift.setToY(-2);
                lift.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                lift.play();
            }
        });
        node.addEventHandler(MouseEvent.MOUSE_EXITED, event -> {
            ScaleTransition scale = new ScaleTransition(Duration.millis(150), node);
            scale.setToX(1);
            scale.setToY(1);
            scale.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
            scale.play();

            if (!(node instanceof Button)) {
                TranslateTransition settle = new TranslateTransition(Duration.millis(170), node);
                settle.setToY(0);
                settle.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                settle.play();
            }
        });
    }

    private static boolean hasAnyClass(Node node, String... classes) {
        for (String styleClass : classes) {
            if (node.getStyleClass().contains(styleClass)) return true;
        }
        return false;
    }
}

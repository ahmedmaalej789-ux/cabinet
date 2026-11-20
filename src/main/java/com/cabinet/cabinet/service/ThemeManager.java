package com.cabinet.cabinet.service;

import com.cabinet.cabinet.HelloApplication;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Window;

import java.net.URL;
import java.util.ArrayList;
import java.util.prefs.Preferences;

public class ThemeManager {

    public enum Theme {
        LIGHT("Clair"),
        DARK("Sombre");

        private final String label;
        Theme(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    private static final String PREF_KEY = "cabinet_theme";
    private static final String DARK_CLASS = "theme-dark";
    private static final Preferences PREFS = Preferences.userNodeForPackage(HelloApplication.class);
    private static ThemeManager instance;

    private final ObjectProperty<Theme> currentTheme = new SimpleObjectProperty<>(Theme.LIGHT);
    private final String styleSheetUrl;

    private ThemeManager() {
        try {
            currentTheme.set(Theme.valueOf(PREFS.get(PREF_KEY, Theme.LIGHT.name())));
        } catch (Exception e) {
            currentTheme.set(Theme.LIGHT);
        }

        URL url = HelloApplication.class.getResource("style.css");
        styleSheetUrl = url != null ? url.toExternalForm() : null;

        // Every window opened from now on (dialogs, alerts, new scenes) gets the theme automatically
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) {
                if (change.wasAdded()) {
                    for (Window w : change.getAddedSubList()) watch(w);
                }
            }
        });
        for (Window w : new ArrayList<>(Window.getWindows())) watch(w);
    }

    public static synchronized ThemeManager getInstance() {
        if (instance == null) {
            instance = new ThemeManager();
        }
        return instance;
    }

    private void watch(Window window) {
        window.sceneProperty().addListener((obs, oldScene, newScene) -> applyTheme(newScene));
        applyTheme(window.getScene());
    }

    public Theme getTheme() { return currentTheme.get(); }

    public ObjectProperty<Theme> themeProperty() { return currentTheme; }

    public boolean isDark() { return currentTheme.get() == Theme.DARK; }

    public void setTheme(Theme theme) {
        currentTheme.set(theme);
        PREFS.put(PREF_KEY, theme.name());
        for (Window w : new ArrayList<>(Window.getWindows())) {
            applyTheme(w.getScene());
        }
    }

    public void toggleTheme() {
        setTheme(isDark() ? Theme.LIGHT : Theme.DARK);
    }

    // Kept for compatibility with older code
    public void registerScene(Scene scene) { applyTheme(scene); }
    public void unregisterScene(Scene scene) { }

    public void applyTheme(Scene scene) {
        if (scene == null) return;
        if (styleSheetUrl != null && !scene.getStylesheets().contains(styleSheetUrl)) {
            scene.getStylesheets().add(styleSheetUrl);
        }
        Parent root = scene.getRoot();
        if (root == null) return;
        root.getStyleClass().remove(DARK_CLASS);
        if (isDark()) {
            root.getStyleClass().add(DARK_CLASS);
        }
    }
}
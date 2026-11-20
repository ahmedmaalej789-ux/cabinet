package com.cabinet.cabinet.service;

import com.cabinet.cabinet.HelloApplication;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Scene;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public class ThemeManager {

    public enum Theme {
        LIGHT("Clair"),
        DARK("Sombre");

        private final String label;
        Theme(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    private static final String PREF_KEY = "aura_medical_theme";
    private static final Preferences PREFS = Preferences.userNodeForPackage(HelloApplication.class);
    private static ThemeManager instance;

    private final ObjectProperty<Theme> currentTheme = new SimpleObjectProperty<>(Theme.LIGHT);
    private final List<Scene> trackedScenes = new ArrayList<>();

    private ThemeManager() {
        String saved = PREFS.get(PREF_KEY, Theme.LIGHT.name());
        try {
            currentTheme.set(Theme.valueOf(saved));
        } catch (Exception e) {
            currentTheme.set(Theme.LIGHT);
        }
    }

    public static synchronized ThemeManager getInstance() {
        if (instance == null) {
            instance = new ThemeManager();
        }
        return instance;
    }

    public Theme getTheme() {
        return currentTheme.get();
    }

    public ObjectProperty<Theme> themeProperty() {
        return currentTheme;
    }

    public boolean isDark() {
        return currentTheme.get() == Theme.DARK;
    }

    public void setTheme(Theme theme) {
        currentTheme.set(theme);
        PREFS.put(PREF_KEY, theme.name());
        refreshAllScenes();
    }

    public void toggleTheme() {
        setTheme(isDark() ? Theme.LIGHT : Theme.DARK);
    }

    public void registerScene(Scene scene) {
        if (scene != null && !trackedScenes.contains(scene)) {
            trackedScenes.add(scene);
            applyTheme(scene);
        }
    }

    public void unregisterScene(Scene scene) {
        trackedScenes.remove(scene);
    }

    public void applyTheme(Scene scene) {
        if (scene == null) return;
        scene.getStylesheets().clear();

        URL baseStyle = HelloApplication.class.getResource("style.css");
        if (baseStyle != null) {
            scene.getStylesheets().add(baseStyle.toExternalForm());
        }

        if (isDark()) {
            URL darkStyle = HelloApplication.class.getResource("dark-theme.css");
            if (darkStyle != null) {
                scene.getStylesheets().add(darkStyle.toExternalForm());
            }
        }
    }

    private void refreshAllScenes() {
        trackedScenes.removeIf(s -> s.getWindow() == null || !s.getWindow().isShowing());
        for (Scene s : new ArrayList<>(trackedScenes)) {
            applyTheme(s);
        }
    }
}

package com.cabinet.cabinet;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class PrescriptionDialogFxmlTest {
    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        if (!started.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("JavaFX toolkit failed to start.");
        }
        Platform.setImplicitExit(false);
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @Test
    void prescriptionDialogFxmlLoadsAndInitializesItsController() throws Exception {
        URL location = HelloApplication.class.getResource("prescription-dialog.fxml");
        assertNotNull(location, "Prescription dialog must be available on the classpath.");

        FutureTask<FXMLLoader> load = new FutureTask<>(() -> {
            FXMLLoader loader = new FXMLLoader(location);
            loader.load();
            return loader;
        });
        Platform.runLater(load);

        FXMLLoader loader = load.get(15, TimeUnit.SECONDS);
        assertNotNull(loader.getController());
        assertNotNull(loader.getRoot());
    }
}

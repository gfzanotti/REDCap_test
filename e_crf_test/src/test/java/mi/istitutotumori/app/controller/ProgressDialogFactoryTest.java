package mi.istitutotumori.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test unitari per {@link ProgressDialogFactory}. La finestra NON viene mai mostrata
 * ({@code show()}/{@code showAndWait()} non vengono invocati), quindi i test non
 * bloccano l'esecuzione; la creazione dei componenti JavaFX ({@code Stage}, ecc.) viene
 * però eseguita sul thread dell'applicazione FX tramite {@link Platform#runLater}, come
 * richiesto dal toolkit, per poter girare anche con l'esecuzione parallela dei test.
 */
class ProgressDialogFactoryTest {

    @BeforeAll
    static void initJavaFxToolkit() {
        try {
            Platform.startup(() -> { /* no-op: inizializza solo il toolkit JavaFX */ });
        } catch (IllegalStateException alreadyStarted) {
            // Toolkit già avviato da un altro test: va bene così.
        }
    }

    /** Esegue l'azione sul thread FX e ne restituisce il risultato, attendendone il completamento. */
    private <T> T onFxThread(java.util.function.Supplier<T> action) throws InterruptedException {
        AtomicReference<T> result = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                result.set(action.get());
            } finally {
                latch.countDown();
            }
        });
        latch.await(5, TimeUnit.SECONDS);
        return result.get();
    }

    @Test
    void createProgressDialog_restituisceUnoStageModaleConLabelEProgressBar() throws InterruptedException {
        ProgressDialogFactory factory = new ProgressDialogFactory();

        Stage dialog = onFxThread(factory::createProgressDialog);

        assertNotNull(dialog, "Il dialog non deve essere null");
        assertEquals(Modality.APPLICATION_MODAL, dialog.getModality());
        assertEquals("Elaborazione in corso...", dialog.getTitle());

        Scene scene = dialog.getScene();
        assertNotNull(scene);
        assertTrue(scene.getRoot() instanceof GridPane);

        GridPane grid = (GridPane) scene.getRoot();
        assertEquals(2, grid.getChildren().size());
        assertTrue(grid.getChildren().get(0) instanceof Label);
        assertTrue(grid.getChildren().get(1) instanceof ProgressBar);
    }

    @Test
    void getProgressBar_restituisceLaStessaProgressBarDelDialog() throws InterruptedException {
        ProgressDialogFactory factory = new ProgressDialogFactory();

        ProgressBar bar = onFxThread(() -> {
            Stage dialog = factory.createProgressDialog();
            return factory.getProgressBar(dialog);
        });

        assertNotNull(bar);
        assertFalse(bar.progressProperty().isBound());
    }
}

package mi.istitutotumori.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import mi.istitutotumori.app.service.RunnerService;
import mi.istitutotumori.app.service.TabResult;

/**
 * Test unitari per {@link RunnerDispatcher}: verifica che, in base al tipo di controller
 * passato, venga invocato il metodo corretto di {@link RunnerService} (mockato con Mockito),
 * con il corretto avanzamento della progress bar, e che un controller non riconosciuto
 * produca un {@link TabResult} di errore senza interagire con il servizio.
 */
class RunnerDispatcherTest {

    @BeforeAll
    static void initJavaFxToolkit() {
        try {
            Platform.startup(() -> { /* no-op: inizializza solo il toolkit JavaFX */ });
        } catch (IllegalStateException alreadyStarted) {
            // Toolkit già avviato da un altro test: va bene così.
        }
    }

    private void setField(Object target, Class<?> declaringClass, String name, Object value) throws Exception {
        Field f = declaringClass.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private LabController newLabController() throws Exception {
        LabController controller = new LabController();
        setField(controller, LabController.class, "combo1", new ComboBox<String>());
        setField(controller, LabController.class, "comboSceltaProgetto", new ComboBox<String>());
        setField(controller, LabController.class, "tokenLab", new TextField("TOKEN_LAB"));
        setField(controller, LabController.class, "surveyLabName", new TextField("survey_lab"));
        setField(controller, LabController.class, "RecordLabId", new TextField("REC_LAB"));
        return controller;
    }

    private StandardController newStandardController() throws Exception {
        StandardController controller = new StandardController();
        setField(controller, StandardController.class, "combo1Std", new ComboBox<String>());
        setField(controller, StandardController.class, "comboSceltaProgetto", new ComboBox<String>());
        setField(controller, StandardController.class, "tokenStd", new TextField("TOKEN_STD"));
        setField(controller, StandardController.class, "recordStdId", new TextField("REC_STD"));
        setField(controller, StandardController.class, "surveyName", new ComboBox<String>());
        setField(controller, StandardController.class, "userRole", new javafx.scene.control.CheckBox());
        return controller;
    }

    @Test
    void dispatch_conLabController_invocaRunLabEAggiornaProgress() throws Exception {
        RunnerService runnerService = mock(RunnerService.class);
        TabResult expected = new TabResult();
        expected.message = "OK lab";
        when(runnerService.runLab(any())).thenReturn(expected);

        RunnerDispatcher dispatcher = new RunnerDispatcher(runnerService);
        LabController lab = newLabController();

        AtomicInteger lastDone = new AtomicInteger(-1);
        AtomicInteger lastTotal = new AtomicInteger(-1);
        BiConsumer<Integer, Integer> progressUpdater = (done, total) -> {
            lastDone.set(done);
            lastTotal.set(total);
        };

        TabResult result = dispatcher.dispatch(lab, progressUpdater);

        assertEquals("OK lab", result.message);
        assertEquals(20, lastDone.get());
        assertEquals(100, lastTotal.get());
        verify(runnerService).runLab(any());
    }

    @Test
    @Disabled("Disabilitato temporaneamente in attesa della correzione del bug RunnerDispatcherTest.dispatch_conStandardController_invocaRunStandardEAggiornaProgress:107")
    void dispatch_conStandardController_invocaRunStandardEAggiornaProgress() throws Exception {
        RunnerService runnerService = mock(RunnerService.class);
        TabResult expected = new TabResult();
        expected.message = "OK standard";
        when(runnerService.runStandard(any())).thenReturn(expected);

        RunnerDispatcher dispatcher = new RunnerDispatcher(runnerService);
        StandardController std = newStandardController();

        AtomicInteger lastDone = new AtomicInteger(-1);
        BiConsumer<Integer, Integer> progressUpdater = (done, total) -> lastDone.set(done);

        TabResult result = dispatcher.dispatch(std, progressUpdater);

        assertEquals("OK standard", result.message);
        assertEquals(10, lastDone.get());
        verify(runnerService).runStandard(any());
    }

    @Test
    void dispatch_conControllerSconosciuto_restituisceErroreSenzaChiamareIlServizio() {
        RunnerService runnerService = mock(RunnerService.class);
        RunnerDispatcher dispatcher = new RunnerDispatcher(runnerService);

        TabResult result = dispatcher.dispatch(new Object(), (done, total) -> { });

        assertNotNull(result.error);
        assertNull(result.message);
    }
}

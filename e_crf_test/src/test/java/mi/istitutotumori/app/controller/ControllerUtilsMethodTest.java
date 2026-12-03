package mi.istitutotumori.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

import javafx.application.Platform;
import javafx.scene.control.TextArea;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test unitari per i metodi di supporto (privati) di {@link ControllerUtilsMethod}, invocati
 * tramite reflection: estrazione dei commenti Javadoc dai sorgenti ({@code scanFolderForDocs}),
 * esclusione delle cartelle "uml", e parsing della dimensione del font dallo stile CSS
 * ({@code getFontSize}). Non vengono mai creati/mostrati {@link javafx.stage.Stage}, quindi
 * i test non richiedono un display e non bloccano l'esecuzione.
 */
class ControllerUtilsMethodTest {

    @BeforeAll
    static void initJavaFxToolkit() {
        try {
            Platform.startup(() -> { /* no-op: inizializza solo il toolkit JavaFX */ });
        } catch (IllegalStateException alreadyStarted) {
            // Toolkit già avviato da un altro test: va bene così.
        }
    }

    private Object invokePrivateStatic(String methodName, Class<?>[] paramTypes, Object... args) throws Exception {
        Method m = ControllerUtilsMethod.class.getDeclaredMethod(methodName, paramTypes);
        m.setAccessible(true);
        return m.invoke(null, args);
    }

    @Test
    void getFontSize_estraeCorrettamenteLaDimensioneDalloStile() throws Exception {
        TextArea area = new TextArea();
        area.setStyle("-fx-font-family: Consolas; -fx-font-size: 18px;");

        int size = (int) invokePrivateStatic("getFontSize", new Class<?>[] { TextArea.class }, area);

        assertEquals(18, size);
    }

    @Test
    void getFontSize_restituisce14SeStileNonContieneFontSize() throws Exception {
        TextArea area = new TextArea();
        area.setStyle("-fx-font-family: Consolas;");

        int size = (int) invokePrivateStatic("getFontSize", new Class<?>[] { TextArea.class }, area);

        assertEquals(14, size);
    }

    @Test
    void scanFolderForDocs_estraeIlCorpoDeiCommentiJavadoc(@TempDir Path tempDir) throws Exception {
        Path javaFile = tempDir.resolve("Esempio.java");
        Files.writeString(javaFile, """
                package demo;

                /**
                 * Prima riga di documentazione.
                 * Seconda riga di documentazione.
                 */
                public class Esempio {
                }
                """);

        StringBuilder sb = new StringBuilder();
        invokePrivateStatic("scanFolderForDocs", new Class<?>[] { File.class, StringBuilder.class },
                tempDir.toFile(), sb);

        String result = sb.toString();
        assertTrue(result.contains("Esempio.java"), "Deve riportare il nome del file sorgente");
        assertTrue(result.contains("Prima riga di documentazione."));
        assertTrue(result.contains("Seconda riga di documentazione."));
    }

    @Test
    void scanFolderForDocs_escludeLeCartelleChiamateUml(@TempDir Path tempDir) throws Exception {
        Path umlDir = tempDir.resolve("uml");
        Files.createDirectories(umlDir);
        Path javaFile = umlDir.resolve("Escluso.java");
        Files.writeString(javaFile, """
                /**
                 * Questo commento NON deve comparire nell'output.
                 */
                public class Escluso {}
                """);

        StringBuilder sb = new StringBuilder();
        invokePrivateStatic("scanFolderForDocs", new Class<?>[] { File.class, StringBuilder.class },
                tempDir.toFile(), sb);

        assertFalse(sb.toString().contains("Questo commento NON deve comparire"),
                "I file dentro una cartella 'uml' devono essere esclusi dalla scansione");
    }

    @AfterEach
    void cleanup() {
        // JUnit 5 @TempDir ripulisce automaticamente le directory temporanee create nei singoli test.
    }
}

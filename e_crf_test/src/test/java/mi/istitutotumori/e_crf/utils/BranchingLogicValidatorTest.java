package mi.istitutotumori.e_crf.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * NOTA: questa classe manipola la system property globale JVM {@code "user.dir"} per
 * simulare diverse working directory. Essendo {@code user.dir} uno stato condiviso a
 * livello di JVM, la classe è annotata con {@link Isolated}: JUnit 5, con l'esecuzione
 * parallela delle classi abilitata (vedi {@code junit-platform.properties}), la eseguirà
 * da sola, senza sovrapposizioni con altri test che leggono file da working directory
 * relative, evitando interferenze/flakiness.
 */
@Isolated
public class BranchingLogicValidatorTest {

    private String originalUserDir = System.getProperty("user.dir");

    @AfterEach
    public void restore() {
        System.setProperty("user.dir", originalUserDir);
    }

    /**
     * Test: legge il file non_blocking_vars.json dalla cartella file_di_servizio
     * durante il build (copiato in target/file_di_servizio).
     * Questo test simula il caricamento dalla working directory di deployment.
     */
    /*
    @Test
    public void testLoadFromFileServizioDirJson() throws Exception {
        // 1. Cerca nella cartella radice del progetto
        Path fileServiziDir = Paths.get("file_di_servizio");
        
        // 2. Se non esiste nella radice, prova a cercarla nella target
        if (!Files.exists(fileServiziDir)) {
            fileServiziDir = Paths.get("target", "file_di_servizio");
        }
        
        Path jsonFile = fileServiziDir.resolve("non_blocking_vars.json");
        
        // CORREZIONE: Se il file non esiste, il test deve fallire SUBITO spiegando quale path ha fallito
        assertTrue(Files.exists(jsonFile), "Il file JSON non è stato trovato nel percorso: " + jsonFile.toAbsolutePath());
        
        // 3. Esegui il parsing del file
        try (InputStream is = Files.newInputStream(jsonFile)) {
            Method m = BranchingLogicValidator.class.getDeclaredMethod("parseJson", InputStream.class);
            m.setAccessible(true);
            
            @SuppressWarnings("unchecked")
            Set<String> res = (Set<String>) m.invoke(null, is);
            
            // 4. Verifiche sui dati
            assertNotNull(res, "Il risultato del parsing non deve essere null");
            assertFalse(res.isEmpty(), "Il Set estratto dal JSON non dovrebbe essere vuoto. Controlla il contenuto di: " + jsonFile.toAbsolutePath());
            assertTrue(res.contains("event-name"), "Il JSON dovrebbe contenere la chiave 'event-name'");
            assertTrue(res.contains("survey-complete"), "Il JSON dovrebbe contenere la chiave 'survey-complete'");
        }
    }
    */

    /**
     * Test: legge il file non_blocking_vars.csv dalla cartella file_di_servizio
     * durante il build (copiato in target/file_di_servizio).
     */
    @Test
    public void testLoadFromFileServizioDir() throws Exception {
        Path fileServiziDir = Paths.get("file_di_servizio");
        if (!Files.exists(fileServiziDir)) {
            fileServiziDir = Paths.get("target", "file_di_servizio");
        }
        
        Path csvFile = fileServiziDir.resolve("non_blocking_vars.csv");
        if (Files.exists(csvFile)) {
            InputStream is = Files.newInputStream(csvFile);
            Method m = BranchingLogicValidator.class.getDeclaredMethod("parseCsv", InputStream.class);
            m.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<String> res = (Set<String>) m.invoke(null, is);
            
            assertNotNull(res);
            assertFalse(res.isEmpty(), "Set da CSV non dovrebbe essere vuoto");
            assertTrue(res.contains("event-name"), "CSV dovrebbe contenere 'event-name'");
            assertTrue(res.contains("project-id"), "CSV dovrebbe contenere 'survey-complete'");
        }
    }

    /**
     * Test: parsing generico di un array JSON in-memory
     */
    @Test
    public void testParseJsonInMemory() throws Exception {
        String json = "[\"custom1\",\"custom2\"]";
        InputStream is = new ByteArrayInputStream(json.getBytes());
        Method m = BranchingLogicValidator.class.getDeclaredMethod("parseJson", InputStream.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        Set<String> res = (Set<String>) m.invoke(null, is);
        assertNotNull(res);
        assertTrue(res.contains("custom1"));
        assertTrue(res.contains("custom2"));
    }

    /**
     * Test: parsing generico di CSV in-memory
     */
    @Test
    public void testParseCsvInMemory() throws Exception {
        String csv = "x,y,z\n";
        InputStream is = new ByteArrayInputStream(csv.getBytes());
        Method m = BranchingLogicValidator.class.getDeclaredMethod("parseCsv", InputStream.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        Set<String> res = (Set<String>) m.invoke(null, is);
        assertNotNull(res);
        assertTrue(res.contains("x"));
        assertTrue(res.contains("y"));
        assertTrue(res.contains("z"));
    }

    /**
     * Test: quando file_di_servizio contiene JSON, questo ha priorità massima.
     */
    @Test
    public void testFileServizioJsonHasPriority() throws Exception {
        Path tmp = Files.createTempDirectory("bltest");
        try {
            // Crea file in file_di_servizio/
            Path fileServiziDir = tmp.resolve("file_di_servizio");
            Files.createDirectories(fileServiziDir);
            Path json = fileServiziDir.resolve("non_blocking_vars.json");
            Files.writeString(json, "[\"servizio-priority\",\"servizio-var\"]");
            
            // Crea anche file nella root (dovrebbe essere ignorato)
            Path rootJson = tmp.resolve("non_blocking_vars.json");
            Files.writeString(rootJson, "[\"root-var\"]");
            
            System.setProperty("user.dir", tmp.toAbsolutePath().toString());

            Method m = BranchingLogicValidator.class.getDeclaredMethod("loadNonBlockingSet");
            m.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<String> res = (Set<String>) m.invoke(null);

            assertNotNull(res);
            assertTrue(res.contains("servizio-priority"), "Dovrebbe contenere valore da file_di_servizio");
            assertTrue(res.contains("servizio-var"), "Dovrebbe contenere valore da file_di_servizio");
            assertFalse(res.contains("root-var"), "Non dovrebbe contenere valori da root (file_di_servizio ha priorità)");
        } finally {
            try { Files.walk(tmp).sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); } catch (Exception e) {}
        }
    }

    /**
     * Test: file CSV in file_di_servizio ha priorità.
     */
    @Test
    public void testFileServizioCsvHasPriority() throws Exception {
        Path tmp = Files.createTempDirectory("bltest");
        try {
            // Crea file in file_di_servizio/
            Path fileServiziDir = tmp.resolve("file_di_servizio");
            Files.createDirectories(fileServiziDir);
            Path csv = fileServiziDir.resolve("non_blocking_vars.csv");
            Files.writeString(csv, "servizio-csv1,servizio-csv2");
            
            // Crea anche file nella root
            Path rootCsv = tmp.resolve("non_blocking_vars.csv");
            Files.writeString(rootCsv, "root-csv");
            
            System.setProperty("user.dir", tmp.toAbsolutePath().toString());

            Method m = BranchingLogicValidator.class.getDeclaredMethod("loadNonBlockingSet");
            m.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<String> res = (Set<String>) m.invoke(null);

            assertNotNull(res);
            assertTrue(res.contains("servizio-csv1"), "Dovrebbe contenere valore da file_di_servizio CSV");
            assertTrue(res.contains("servizio-csv2"), "Dovrebbe contenere valore da file_di_servizio CSV");
            assertFalse(res.contains("root-csv"), "Non dovrebbe contenere valori da root");
        } finally {
            try { Files.walk(tmp).sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); } catch (Exception e) {}
        }
    }

    /**
     * Test: se file_di_servizio non ha file, cerca nella root.
     */
    @Test
    public void testFallbackToRootWhenFileServizioEmpty() throws Exception {
        Path tmp = Files.createTempDirectory("bltest");
        try {
            // Crea file_di_servizio vuota
            Path fileServiziDir = tmp.resolve("file_di_servizio");
            Files.createDirectories(fileServiziDir);
            
            // Crea file nella root
            Path rootJson = tmp.resolve("non_blocking_vars.json");
            Files.writeString(rootJson, "[\"root-json\"]");
            
            System.setProperty("user.dir", tmp.toAbsolutePath().toString());

            Method m = BranchingLogicValidator.class.getDeclaredMethod("loadNonBlockingSet");
            m.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<String> res = (Set<String>) m.invoke(null);

            assertNotNull(res);
            assertTrue(res.contains("root-json"), "Dovrebbe contenere valore da root quando file_di_servizio è vuota");
        } finally {
            try { Files.walk(tmp).sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); } catch (Exception e) {}
        }
    }

    /**
     * Test: quando working dir è vuota, il caricamento dovrebbe usare il fallback.
     * Questo test verifica il comportamento quando nessun file esterno è disponibile.
     */
    @Test
    public void testFallbackWhenNoFilesAvailable() throws Exception {
        Path tmp = Files.createTempDirectory("bltest_fallback");
        try {
            // Imposta working dir temporanea (nessun file candidato)
            System.setProperty("user.dir", tmp.toAbsolutePath().toString());

            Method m = BranchingLogicValidator.class.getDeclaredMethod("loadNonBlockingSet");
            m.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<String> res = (Set<String>) m.invoke(null);

            assertNotNull(res);
            // Fallback dovrebbe contenere almeno "event-name"
            assertTrue(res.contains("event-name"), "Dovrebbe contenere fallback 'event-name'");
        } finally {
            try { Files.walk(tmp).sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); } catch (Exception e) {}
        }
    }
}

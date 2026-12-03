package mi.istitutotumori.e_crf.utils;

import java.util.*;
import java.util.regex.*;
import java.io.*;
import java.nio.file.*;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import mi.istitutotumori.e_crf.AbstractInstrument;
import mi.istitutotumori.e_crf.Field;

public class BranchingLogicValidator {
    
    private static final Logger log = LogManager.getLogger("bl_Logger");
    // FIX: il nome del logger doveva essere "bl_LoggerProject" (typo mancava la "t" finale).
    // Con il nome errato log4j2 non trovava la configurazione dedicata e le righe finivano
    // sul Root logger (console/otherLOG.log) invece che su BranchingLogicProjectBloccanti.log
    private static final Logger projectLog = LogManager.getLogger("bl_LoggerProject");

    // Variabili che non bloccano la validazione della branching logic.
    // Vengono caricate da file esterno nella cartella file_di_servizio (working dir al deployment).
    // Formato supportato: JSON (array) o CSV (valori separati da virgola).
    // Ordine di ricerca: (1) working directory -> (2) fallback hard-coded
    // NOTA: il set viene ricaricato ad OGNI creazione di una nuova istanza di
    // BranchingLogicValidator (quindi ad ogni esecuzione del tasto RUN, che crea
    // una nuova istanza tramite InstrumentsProj.validateAllBranchingLogic()).
    // In questo modo eventuali modifiche ai file in file_di_servizio vengono
    // recepite senza dover riavviare l'applicazione/jar.
    private final Set<String> nonBlocking;
    private static final Pattern VAR_PATTERN = Pattern.compile("\\[(.*?)\\]");

    public BranchingLogicValidator() {
        this.nonBlocking = loadNonBlockingSet();
    }

    private static Set<String> loadNonBlockingSet() {
        // Nominali possibili: preferiamo JSON, poi CSV
        String[] candidateFiles = {"non_blocking_vars.json", "non_blocking_vars.csv"};

        Path wd = Paths.get(System.getProperty("user.dir"));
        log.debug("Loading configuration from working directory: {}", wd.toAbsolutePath());

        // 1) Cerca nella cartella file_di_servizio/ (prioritario)
        Path fileServiziDir = wd.resolve("file_di_servizio");
        for (String fname : candidateFiles) {
            Path p = fileServiziDir.resolve(fname);
            Set<String> set = tryLoadFromPath(p);
            if (!set.isEmpty()) {
                log.info("Loaded NON_BLOCKING vars from {}", p.toAbsolutePath());
                return Collections.unmodifiableSet(set);
            }
        }

        // 2) Fallback: cerca nella root della working directory
        for (String fname : candidateFiles) {
            Path p = wd.resolve(fname);
            Set<String> set = tryLoadFromPath(p);
            if (!set.isEmpty()) {
                log.info("Loaded NON_BLOCKING vars from {}", p.toAbsolutePath());
                return Collections.unmodifiableSet(set);
            }
        }

        // 3) Fallback finale: valore hard-coded
        log.info("Using default NON_BLOCKING vars (fallback)");
        return Set.of("event-name");
    }

    private static Set<String> tryLoadFromPath(Path p) {
        if (Files.exists(p) && Files.isRegularFile(p) && Files.isReadable(p)) {
            try (InputStream is = Files.newInputStream(p)) {
                if (p.getFileName().toString().endsWith(".json")) {
                    return parseJson(is);
                } else {
                    return parseCsv(is);
                }
            } catch (IOException e) {
                log.warn("Errore leggendo file {}: {}", p.toAbsolutePath(), e.getMessage());
            }
        }
        return Collections.emptySet();
    }

    private static Set<String> parseJson(InputStream is) {
        try {
            ObjectMapper om = new ObjectMapper();
            String[] arr = om.readValue(is, String[].class);
            Set<String> s = new HashSet<>();
            for (String a : arr) {
                if (a != null && !a.isBlank()) s.add(a.trim());
            }
            return s;
        } catch (Exception e) {
            log.warn("parseJson failed: {}", e.getMessage());
            return Collections.emptySet();
        }
    }

    private static Set<String> parseCsv(InputStream is) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
            Set<String> s = new HashSet<>();
            String line;
            while ((line = br.readLine()) != null) {
                // split on comma, semicolon or whitespace
                String[] parts = line.split("[,;\\s]+");
                for (String p : parts) {
                    String t = p.trim();
                    if (t.startsWith("\"") && t.endsWith("\"")) {
                        t = t.substring(1, t.length() - 1).trim();
                    }
                    if (!t.isEmpty()) s.add(t);
                }
            }
            return s;
        } catch (Exception e) {
            log.warn("parseCsv failed: {}", e.getMessage());
            return Collections.emptySet();
        }
    }

    public record BranchingResult(String logic, String annotationExtra, Set<String> removedVars) {}

    public BranchingResult validate(List<String> instrumentVars, String logic) {

        if (logic == null || logic.isBlank()) {
            return new BranchingResult("", "", Set.of());
        }
        
        log.info("Validazione branching logic: {}", logic);

        Matcher matcher = VAR_PATTERN.matcher(logic);
        Set<String> varsFound = new HashSet<>();

        while (matcher.find()) {
            varsFound.add(matcher.group(1));
        }

        Set<String> removed = new HashSet<>();

        for (String var : varsFound) {
            if (nonBlocking.contains(var)) {
                log.debug("Variabile non bloccante ignorata: {}", var);
                continue;
            }
            if (!instrumentVars.contains(var)) {
                removed.add(var);
                //log.warn("Variabile NON presente nell'Instrument: {}  | BL: {}", var, logic);
                log.warn("Variabile NON presente nell'Instrument: {}", var);
            }
        }

        if (!removed.isEmpty()) {
            log.info("Branching logic BLOCCANTE rilevata: {}", logic);
            return new BranchingResult("", logic, removed);
        }

        return new BranchingResult(logic, "", Set.of());
    }

    /**
     * Valida l'intero progetto REDCap rappresentato da una lista di AbstractInstrument.
     * Per ogni Field di ogni Instrument esegue la validazione della branching_logic
     * usando la lista globale delle variabili del progetto. Se un Field viene modificato
     * dalla validazione (branching logic spostata in annotation), viene sostituito nella
     * lista dei fields dell'instrument.
     *
     * Restituisce una mappa (instrumentName -> set di variabili rimosse) utile per report/log.
     */
    public Map<String, Set<String>> validateProject(List<AbstractInstrument> instruments) {
        return validateProject(instruments, true);
    }

    /**
     * Valida il progetto. Se restoreFromAnnotation è true, prima ripristina
     * eventuali branching logic salvate in field_annotation e poi riesegue
     * la validazione su tutto il progetto con la lista completa delle variabili.
     */
    public Map<String, Set<String>> validateProject(List<AbstractInstrument> instruments, boolean restoreFromAnnotation) {
        if (instruments == null || instruments.isEmpty()) {
            return Collections.emptyMap();
        }
        // Optionally restore branching logic from annotations first
        if (restoreFromAnnotation) {
            for (AbstractInstrument inst : instruments) {
                List<Field> fields = inst.getFields();
                for (int idx = 0; idx < fields.size(); idx++) {
                    Field f = fields.get(idx);
                    Field restored = f.restoreBranchingFromAnnotation();
                    if (restored != f) {
                        fields.set(idx, restored);
                        projectLog.info("Restored branching logic from annotation for field {} of instrument {}", f.getFieldName(), inst.getName());
                    }
                }
            }
        }

        // costruisci la lista globale di variabili disponibili nel progetto
        List<String> globalVars = instruments.stream()
                .flatMap(i -> i.getVariableNameSet().stream())
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        Map<String, Set<String>> removedPerInstrument = new HashMap<>();

        for (AbstractInstrument inst : instruments) {
            String instName = inst.getName();
            List<Field> fields = inst.getFields();
            for (int idx = 0; idx < fields.size(); idx++) {
                Field original = fields.get(idx);
                String logic = original.getBranchingLogic();
                if (logic == null || logic.isBlank()) {
                    continue;
                }

                // Un'UNICA chiamata a validate(): prima si otteneva lo stesso risultato
                // due volte (una dentro validateBranchingLogic() e una qui per il log).
                BranchingResult res = this.validate(globalVars, logic);
                if (!res.removedVars().isEmpty()) {
                    Field validated = original.applyBranchingResult(res);
                    fields.set(idx, validated);

                    removedPerInstrument.computeIfAbsent(instName, k -> new HashSet<>())
                            .addAll(res.removedVars());
                    projectLog.info("Instrument {}: removedVars={}", instName, res.removedVars());
                }
            }
        }

        return removedPerInstrument;
    }
}

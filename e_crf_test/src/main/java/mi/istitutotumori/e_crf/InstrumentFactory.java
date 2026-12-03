package mi.istitutotumori.e_crf;

import java.io.IOException;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.opencsv.exceptions.CsvValidationException;

/**
 * Factory per la creazione degli {@link AbstractInstrument} concreti
 * ({@link LabInstrument}, {@link ConfLabDataInstrument}, {@link StandardInstrument},
 * {@link InitInstrument}), a partire da un tipo testuale e da parametri variabili.
 * <p>
 * Centralizza la logica di dispatch/costruzione in modo che i chiamanti
 * (es. {@link InstrumentsProjBuilder}) non debbano conoscere i dettagli
 * costruttivi delle singole implementazioni.
 *
 * @author Gianfranco Zanotti
 */
public class InstrumentFactory {

    /**
     * Crea un {@link AbstractInstrument} in base al tipo richiesto.
     * 
     * @param type "lab" / "laboratory", "configlabdata", "standard" / "std", "criteria", "init"
     * @param name nome dello strumento (Form Name)
     * @param params parametri opzionali specifici del tipo di instrument
     * @return l'{@link AbstractInstrument} pronto all'uso
     * @throws Exception in caso di errore nella costruzione dello specifico instrument
     * @throws IllegalArgumentException se il tipo o i parametri non sono validi
     */
    public static AbstractInstrument createInstrument(String type, String name, Object... params) 
            throws Exception {
        return switch (type.toLowerCase()) {
            case "lab", "laboratory" -> createLabInstrument(name, params);
            case "configlabdata" -> createConfLabDataInstrument(name, params);
            case "standard", "std" -> createStandardInstrument(name, params);
            case "criteria" -> createCriteriaInstrument(name, params);
            case "configsurvey" -> createConfigurationSurveyInstrument(name, params);
            case "init" -> InitInstrument.getInit();
            
            default -> throw new IllegalArgumentException("Tipo di instrument non supportato: " + type);
        };
    }

    // ---------------- LabInstrument ----------------
    private static AbstractInstrument createLabInstrument(String name, Object... params) throws Exception {
        if (params.length == 0) {
            return new LabInstrument(); // costruttore default
        } 
        if (params.length == 3 && params[0] instanceof String recordId && params[1] instanceof String form) {
            return new LabInstrument(recordId, form, name);
        }
        throw new IllegalArgumentException("Parametri non validi per LabInstrument");
    }
    
    // ---------------- Configuration of LabInstrument ----------------
    private static AbstractInstrument createConfLabDataInstrument(String name, Object... params) throws Exception {
        if (params.length == 0) {
            return new ConfLabDataInstrument(); // costruttore default
        } 
        if (params.length == 3 && params[0] instanceof String recordId && params[1] instanceof String form) {
            return new ConfLabDataInstrument(recordId, form, name);
        }
        throw new IllegalArgumentException("Parametri non validi per ConfigLabInstrument");
    }

    // ---------------- StandardInstrument ----------------
    private static AbstractInstrument createStandardInstrument(String name, Object... params) 
            throws CsvValidationException, IOException {
        
        if (params.length == 0) {
            return new StandardInstrument(name); // costruttore default
        } 
        
        if (params.length == 1) {
            Object arg = params[0];
            
            if (arg instanceof String csv) {
                return new StandardInstrument(name, csv); // CSV come stringa
            }
            
            if (arg instanceof JsonNode jsonNode) {
                return new StandardInstrument(name, jsonNode); // JsonNode
            }
        }
        
        throw new IllegalArgumentException("Parametri non validi per StandardInstrument");
    }

    // ---------------- CriteriaInstrument ----------------
    /**
     * Costruisce lo strumento "Criteria" a partire dall'array JSON dell'export record REDCap.
     * Richiede esattamente un parametro di tipo {@link JsonNode}.
     */
    private static AbstractInstrument createCriteriaInstrument(String name, Object... params) {
        if (params.length == 1 && params[0] instanceof JsonNode jsonNode) {
            return new CriteriaInstrument(name, jsonNode);
        }
        throw new IllegalArgumentException("Parametri non validi per CriteriaInstrument");
    }

    // ---------------- ConfigurationSurveyInstrument ----------------
    /**
     * Costruisce lo strumento di configurazione delle survey.
     * Richiede esattamente un parametro: la lista dei nomi delle variabili ({@code List<String>}).
     */
    @SuppressWarnings("unchecked")
    private static AbstractInstrument createConfigurationSurveyInstrument(String name, Object... params) {
        if (params.length == 1 && params[0] instanceof List<?> list) {
            return new ConfigurationSurveyInstrument(name, (List<String>) list);
        }
        throw new IllegalArgumentException("Parametri non validi per ConfigurationSurveyInstrument");
    }
}

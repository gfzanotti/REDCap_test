package mi.istitutotumori.tdd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import mi.istitutotumori.apiredcap.ApiService;
import mi.istitutotumori.e_crf.InstrumentsProj;
import mi.istitutotumori.e_crf.InstrumentsProjBuilder;
import mi.istitutotumori.e_crf.sanitize.SanitizerApi;
import mi.istitutotumori.e_crf.utils.YamlConfig;

class TddBuildInstConsensoFromSurvey implements SanitizerApi {

    private static final String USER_ID = "";

    /** Survey da cui leggere i campi che compongono la stringa di controllo. */
    private static final String SURVEY_FORM = "";

    /** Instrument dei metadata da filtrare nel progetto TEST_Tools. */
    private static final String INSTRUMENT_CONSENSO = "consenso";

    /** Progetto REDCap di destinazione (chiave di "progetti_api" in config.yml) per l'import. */
    private static final String PROGETTO_DESTINAZIONE = "";

    /**
     * Campi del record che compongono la stringa di controllo, nell'ordine indicato:
     * il valore di ciascuno diventa una cifra della stringa (es. "111").
     */
    private static final List<String> CAMPI_CONTROLLO = List.of("tipo_studio", "lingua", "consenso");

    /**
     * Formato di field_note valido: una o più triplette di 3 cifre separate da virgola,
     * con parentesi tonde opzionali. Es.: "(123, 234)", "011", "(001,110)".
     * Le note che non rispettano il formato (testo libero) non partecipano al match.
     */
    private static final Pattern PATTERN_NOTA =
            Pattern.compile("^\\(?\\s*\\d{3}(\\s*,\\s*\\d{3})*\\s*\\)?$");

    // --------------------------------------------------
    // METODI COMUNI
    // --------------------------------------------------

    /**
     * Costruisce la stringa di controllo concatenando i valori dei campi
     * {@link #CAMPI_CONTROLLO} del record (es. tipo_studio=1, lingua=1, consenso=1 -> "111").
     *
     * @param record JsonNode restituito da {@code ApiService.getSurveyRecord}
     * @return stringa di cifre, una per campo, nell'ordine di {@link #CAMPI_CONTROLLO}
     * @throws IllegalStateException se un campo manca o non contiene una singola cifra
     */
    static String costruisciStringaControllo(JsonNode record) {
        StringBuilder sb = new StringBuilder();
        for (String campo : CAMPI_CONTROLLO) {
            JsonNode nodo = record.get(campo);
            // Il valore mancante viene trattato come stringa vuota, quindi non valido.
            String valore = nodo == null ? "" : nodo.asText().trim();
            if (!valore.matches("\\d")) {
                throw new IllegalStateException(
                        "Campo '" + campo + "' del record non valido: '" + valore + "'");
            }
            sb.append(valore);
        }
        return sb.toString();
    }

    /**
     * Verifica se una singola tripletta (es. "011") corrisponde alla stringa di controllo.
     * Ogni posizione deve essere uguale alla cifra di controllo, oppure essere {@code 0}
     * (jolly: vale per qualsiasi cifra). Es.: "011" corrisponde a "111", "001" a "101".
     *
     * @param tripletta tripletta di 3 cifre presa da field_note
     * @param controllo stringa di controllo di 3 cifre
     * @return {@code true} se tutte le posizioni corrispondono
     */
    static boolean matchTripletta(String tripletta, String controllo) {
        for (int i = 0; i < tripletta.length(); i++) {
            char cifraNota = tripletta.charAt(i);
            if (cifraNota != '0' && cifraNota != controllo.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Verifica se il valore di field_note corrisponde alla stringa di controllo.
     * Il field è selezionato se ALMENO UNA delle triplette della lista corrisponde.
     *
     * @param fieldNote valore di field_note (può essere {@code null})
     * @param controllo stringa di controllo di 3 cifre
     * @return {@code true} se la nota è in formato valido e una tripletta corrisponde
     */
    static boolean matchNota(String fieldNote, String controllo) {
        if (fieldNote == null) {
            return false;
        }
        String nota = fieldNote.trim();
        if (!PATTERN_NOTA.matcher(nota).matches()) {
            return false;
        }
        // Rimuove parentesi e spazi, poi separa le triplette per virgola.
        String contenuto = nota.replaceAll("[()\\s]", "");
        for (String tripletta : contenuto.split(",")) {
            if (matchTripletta(tripletta, controllo)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Filtra i metadata (data dictionary) tenendo solo i field il cui field_note
     * corrisponde alla stringa di controllo. I field vengono restituiti come nei metadata
     * originali, nello stesso ordine.
     *
     * @param metadata array JsonNode dei metadata REDCap
     * @param controllo stringa di controllo di 3 cifre
     * @return lista dei field con match positivo
     */
    static List<JsonNode> filtraFieldsPerControllo(JsonNode metadata, String controllo) {
        List<JsonNode> selezionati = new ArrayList<>();
        for (JsonNode field : metadata) {
            // asText(null) evita il valore "null" testuale se field_note manca.
            if (matchNota(field.path("field_note").asText(null), controllo)) {
                selezionati.add(field);
            }
        }
        return selezionati;
    }

    /**
     * Costruisce il data dictionary del nuovo progetto come array JSON dei field selezionati.
     * REDCap non consente di creare un progetto tramite API: questo JSON può essere importato
     * (ApiService.setMetadata) in un progetto vuoto già esistente.
     *
     * @param selezionati field con match positivo
     * @return ArrayNode pronto per l'import dei metadata
     */
    static ArrayNode costruisciProgettoJson(List<JsonNode> selezionati) {
        ArrayNode progetto = mapper.createArrayNode();
        selezionati.forEach(progetto::add);
        return progetto;
    }

    /**
     * Imposta {@code branching_logic} a stringa vuota su tutti i field del progetto.
     * Lavora su copie dei field, senza modificare i metadata originali.
     * Fa la stessa cosa per {@code field_note}, che non deve essere importata nel nuovo progetto.
     *
     * @param progetto array dei field del progetto (aggiornato in place)
     */
    static void svuotaBranchingLogic(ArrayNode progetto) {
        for (int i = 0; i < progetto.size(); i++) {
            JsonNode field = progetto.get(i);
            if (field instanceof ObjectNode) {
                ObjectNode copia = ((ObjectNode) field).deepCopy();
                copia.put("branching_logic", "");
                copia.put("field_note", "");
                progetto.set(i, copia);
            }
        }
    }

    /**
     * Costruisce un {@link InstrumentsProj} raggruppando i field selezionati per form_name
     * (uno {@code StandardInstrument} per ogni form, nell'ordine di comparsa).
     *
     * @param selezionati field con match positivo
     * @return InstrumentsProj pronto per essere stampato con System.out.println
     * @throws Exception in caso di errore nella costruzione degli instrument
     */
    static InstrumentsProj costruisciInstrumentsProj(List<JsonNode> selezionati) throws Exception {
        Map<String, ArrayNode> perForm = new LinkedHashMap<>();
        for (JsonNode field : selezionati) {
            String formName = field.path("form_name").asText();
            perForm.computeIfAbsent(formName, k -> mapper.createArrayNode()).add(field);
        }
        InstrumentsProjBuilder builder = new InstrumentsProjBuilder();
        for (Map.Entry<String, ArrayNode> e : perForm.entrySet()) {
            builder.addInstrument("standard", e.getKey(), e.getValue());
        }
        return builder.build();
    }

    // --------------------------------------------------
    // FINE METODI COMUNI
    // --------------------------------------------------


    // --------------------------------------------------
    // TEST CONSENSO_3 FILTRATO PER STRINGA DI CONTROLLO
    // --------------------------------------------------

    /**
     * Flusso completo:
     * 1. legge il record e costruisce la stringa di controllo (es. "111");
     * 2. estrae i metadata dell'instrument consenso_3 dal progetto TEST_Tools;
     * 3. seleziona i field il cui field_note corrisponde alla stringa di controllo;
     * 4. salva il data dictionary del nuovo progetto in target/tdd;
     * 5. serializza il data dictionary e lo importa via API in testGian_2.
     */
    @Test
    void testFiltraConsenso3PerStringaControllo() throws Exception {

        // 1. Stringa di controllo dal record (tipo_studio + lingua + consenso).
        JsonNode record = ApiService.getSurveyRecord(USER_ID, SURVEY_FORM);
        String controllo = costruisciStringaControllo(record);
        System.out.println("Stringa di controllo: " + controllo);
        System.out.println("Survey:");
        System.out.println(record.toPrettyString());
        assertEquals(CAMPI_CONTROLLO.size(), controllo.length());

        // 2. Metadata dell'instrument consenso_3 dal progetto TEST_Tools (formato JSON).
        String tokenTools = YamlConfig.getToken(YamlConfig.PROGETTO_ECRF_TOOLS);
        JsonNode metadata = (JsonNode) ApiService.getMetadata(
                tokenTools, "json", "json", null, INSTRUMENT_CONSENSO);
        assertTrue(metadata.isArray() && metadata.size() > 0,
                "Nessun metadata trovato per l'instrument " + INSTRUMENT_CONSENSO);
        System.out.println("Field letti da " + INSTRUMENT_CONSENSO + ": " + metadata.size());
        System.out.println(metadata.toPrettyString());

        // 3. Filtro per match del field_note con la stringa di controllo.
        List<JsonNode> selezionati = filtraFieldsPerControllo(metadata, controllo);
        System.out.println("Field con match positivo: " + selezionati.size());
        selezionati.forEach(f ->
                System.out.println(" - " + f.path("field_name").asText()
                        + " (field_note: " + f.path("field_note").asText() + ")"));

        // 4. Data dictionary del nuovo progetto, salvato in target/tdd per l'import.
        ArrayNode progetto = costruisciProgettoJson(selezionati);
        svuotaBranchingLogic(progetto);
        Path output = Paths.get("target", "tdd", INSTRUMENT_CONSENSO + "_" + controllo + ".json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, progetto.toPrettyString(), StandardCharsets.UTF_8);
        System.out.println("Progetto salvato in: " + output.toAbsolutePath());

        assertEquals(selezionati.size(), progetto.size());

        // 5. Serializzazione del progetto e invio tramite API al progetto di destinazione.
        String payload = progetto.toString();
        String tokenDestinazione = YamlConfig.getToken(PROGETTO_DESTINAZIONE);
        String risposta = ApiService.setMetadata(tokenDestinazione, "json", payload);
        System.out.println("Import metadata in " + PROGETTO_DESTINAZIONE + ": " + risposta);
        assertFalse(risposta.isBlank());
    }

    /**
     * Test offline (senza chiamate REDCap) della logica di match, con i casi della specifica
     * e con le note reali presenti in consenso_3.
     */
    @Test
    void testMatchNotaConJolly() {
        // Jolly '0': 011, 101, 110, 001 corrispondono a 111.
        assertTrue(matchNota("011", "111"));
        assertTrue(matchNota("101", "111"));
        assertTrue(matchNota("110", "111"));
        assertTrue(matchNota("001", "111"));
        // Lista di triplette: basta che una corrisponda.
        assertTrue(matchNota("(123, 111)", "111"));
        assertTrue(matchNota("(410, 013)", "013"));

        // Nessuna corrispondenza.
        assertFalse(matchNota("123", "111"));
        assertFalse(matchNota("(410, 013)", "111"));
        assertFalse(matchNota("(013, 015)", "111"));
        assertFalse(matchNota("014", "111"));

        // Note vuote, nulle o testo libero non partecipano al match.
        assertFalse(matchNota(null, "111"));
        assertFalse(matchNota("", "111"));
        assertFalse(matchNota("How many ?", "111"));
    }
}
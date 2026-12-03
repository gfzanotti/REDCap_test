package mi.istitutotumori.e_crf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import mi.istitutotumori.apiredcap.ApiService;
import mi.istitutotumori.e_crf.utils.SerializeInst2CsvString;

/**
 * Test di {@link CriteriaInstrument} e del relativo caso nella {@link InstrumentFactory}.
 * <p>
 * I test "API" recuperano i dati reali dall'export record REDCap (record 10,
 * survey di esclusione e di inclusione) e richiedono quindi connessione al server.
 * I test "offline" usano JSON statici e coprono i casi limite.
 * <p>
 * Il test {@link #exportProvaCriteriaCsv()} salva il CSV dei metadati in
 * {@code <user.home>/Desktop/OutPutREDCap/provaCriteria.csv}, come per i progetti interi.
 */
class CriteriaInstrumentTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private static final String RECORD_ID = "14";
	private static final String FORM_EXCLUSION = "survey_exclusion_criteria";
	private static final String FORM_INCLUSION = "survey_inclusion_criteria";
	private static final String INSTRUMENT_NAME = "Criteria";
	private static final String OUTPUT_DIR = System.getProperty("user.home") + "/Desktop/OutPutREDCap";
	private static final String CSV_NAME = "provaCriteria.csv";

	/** Cache dell'export unito (esclusione + inclusione), recuperato una sola volta. */
	private static JsonNode apiExport;

	/** Export statico con gruppo ec disattivato (test offline). */
	private static final String EXPORT_STATIC = """
			[
			  {"record":"10","field_name":"ec_present","value":"0"},
			  {"record":"10","field_name":"ec_1","value":"Emergency surgery"},
			  {"record":"10","field_name":"ic_present","value":"1"},
			  {"record":"10","field_name":"ic_1","value":"Age 18 years or older"}
			]
			""";

	// ------------------------------------------------------------------
	// Helper
	// ------------------------------------------------------------------

	private static JsonNode parse(String json) throws Exception {
		return MAPPER.readTree(json);
	}

	/**
	 * Recupera da REDCap i due export (esclusione e inclusione) e li unisce in un unico array.
	 * Il risultato è messo in cache per evitare chiamate ripetute.
	 */
	private static synchronized JsonNode fetchCriteriaExport() throws IOException {
		if (apiExport == null) {
			ArrayNode merged = MAPPER.createArrayNode();
			for (String form : List.of(FORM_EXCLUSION, FORM_INCLUSION)) {
				JsonNode node = ApiService.getSurveyRecord(RECORD_ID, form);
				if (node != null && node.isArray()) {
					for (JsonNode row : node) {
						merged.add(row);
					}
				}
			}
			apiExport = merged;
		}
		return apiExport;
	}

	private static CriteriaInstrument criteriaFromApi() throws IOException {
		return new CriteriaInstrument(INSTRUMENT_NAME, fetchCriteriaExport());
	}

	// ------------------------------------------------------------------
	// Test su dati reali (API REDCap)
	// ------------------------------------------------------------------

	@Test
	void buildsYesNoFieldsFromApiExport() throws Exception {
		CriteriaInstrument inst = criteriaFromApi();

		assertEquals(INSTRUMENT_NAME, inst.getName());
		assertTrue(inst.getFields().isEmpty(), "Nessun criterio ricavato dall'API");

		for (Field f : inst.getFields()) {
			assertEquals("yesno", f.getFieldType(), "tipo errato per " + f.getFieldName());
			assertEquals(INSTRUMENT_NAME, f.getFormName());
			assertTrue(f.getFieldName().startsWith("ec_") || f.getFieldName().startsWith("ic_"),
					"nome criterio inatteso: " + f.getFieldName());
			assertFalse(f.getFieldName().endsWith("_present"), "il flag non dovrebbe essere un field");
			assertFalse(f.getFieldLabel().isBlank(), "label vuota per " + f.getFieldName());
		}
	}

	@Test
	void presentFlagsAreNotFieldsFromApi() throws Exception {
		CriteriaInstrument inst = criteriaFromApi();

		assertNull(inst.getField("ec_present"));
		assertNull(inst.getField("ic_present"));
	}

	@Test
	void factoryCreatesCriteriaInstrumentFromApi() throws Exception {
		AbstractInstrument inst = InstrumentFactory.createInstrument("criteria", INSTRUMENT_NAME, fetchCriteriaExport());

		assertInstanceOf(CriteriaInstrument.class, inst);
		assertTrue(inst.getFields().isEmpty());
	}

	/**
	 * Esporta il CSV dei metadati dello strumento "Criteria" nello stesso formato
	 * dei progetti interi (con il Record ID come primo instrument).
	 */
	@Test
	void exportProvaCriteriaCsv() throws Exception {
		AbstractInstrument criteria = InstrumentFactory.createInstrument("criteria", INSTRUMENT_NAME, fetchCriteriaExport());
		List<AbstractInstrument> instruments = List.of(InitInstrument.getInit(), criteria);

		Path out = Path.of(OUTPUT_DIR, CSV_NAME);
		new SerializeInst2CsvString().toCsvFile(instruments, out.toString());

		assertTrue(Files.exists(out), "CSV non creato: " + out);
		assertTrue(Files.size(out) > 0, "CSV vuoto: " + out);
		String content = Files.readString(out);
		assertTrue(content.contains("field_name"), "intestazione CSV mancante");
		assertFalse(content.contains("yesno"), "tipo yesno assente nel CSV");
	}

	// ------------------------------------------------------------------
	// Test offline (casi limite con JSON statico)
	// ------------------------------------------------------------------

	@Test
	void groupWithPresentFlagZeroIsSkipped() throws Exception {
		CriteriaInstrument inst = new CriteriaInstrument(INSTRUMENT_NAME, parse(EXPORT_STATIC));

		assertNull(inst.getField("ec_1"));
		assertEquals(List.of("ic_1"), inst.getVariableNameSet());
	}

	@Test
	void duplicatedFieldNamesKeepFirstOccurrence() throws Exception {
		String json = """
				[
				  {"record":"10","field_name":"ic_present","value":"1"},
				  {"record":"10","field_name":"ic_1","value":"First"},
				  {"record":"11","field_name":"ic_1","value":"Second"}
				]
				""";
		CriteriaInstrument inst = new CriteriaInstrument(INSTRUMENT_NAME, parse(json));

		assertEquals(1, inst.getFields().size());
		assertEquals("First", inst.getField("ic_1").getFieldLabel());
	}

	@Test
	void nullInputYieldsEmptyInstrument() {
		CriteriaInstrument inst = new CriteriaInstrument(INSTRUMENT_NAME, null);
		assertEquals(INSTRUMENT_NAME, inst.getName());
		assertTrue(inst.getFields().isEmpty());
	}

	@Test
	void factoryRejectsInvalidParams() {
		assertThrows(IllegalArgumentException.class,
				() -> InstrumentFactory.createInstrument("criteria", INSTRUMENT_NAME, "not-a-json"));
	}
}

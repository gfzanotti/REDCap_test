package mi.istitutotumori.e_crf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * {@link AbstractInstrument} per lo strumento "Criteria" (criteri di esclusione
 * e di inclusione).
 * <p>
 * Input: l'array JSON restituito dall'export record dell'API REDCap, nel formato
 * long {@code [{ "record": "10", "field_name": "ec_1", "value": "..." }, ...]}.
 * <p>
 * Regole di costruzione dei {@link Field}:
 * <ul>
 *   <li>{@code fieldName} = {@code field_name} dell'export (es. {@code ec_1}, {@code ic_4})</li>
 *   <li>{@code fieldLabel} = {@code value} dell'export (testo del criterio)</li>
 *   <li>{@code fieldType} = {@code "yesno"} (tipo Yes/No di REDCap, senza select choices)</li>
 *   <li>{@code formName} = nome dell'instrument passato al costruttore</li>
 * </ul>
 * Gestione dei flag di presenza: un gruppo di criteri ("ec" o "ic") viene incluso
 * solo se il relativo flag {@code ec_present} / {@code ic_present} ha valore {@code "1"}.
 * I flag {@code *_present} non vengono mai trasformati in field.
 * Eventuali duplicati di {@code field_name} (es. export di più record) vengono
 * ignorati: resta la prima occorrenza.
 *
 * @author Gianfranco Zanotti
 */
public class CriteriaInstrument implements AbstractInstrument {

	/** Tipo REDCap usato per tutti i criteri. */
	static final String FIELD_TYPE = "yesno";
	/** Suffisso dei flag di presenza (es. {@code ec_present}). */
	static final String PRESENT_SUFFIX = "_present";
	/** Valore del flag di presenza che abilita il gruppo di criteri. */
	static final String PRESENT_FLAG = "1";

	private final String name;
	private final List<Field> fields = new ArrayList<>();

	/**
	 * Costruisce l'instrument a partire dall'export record REDCap.
	 *
	 * @param name    nome dell'instrument (Form Name), es. "Criteria"
	 * @param records array JSON dell'export (campi {@code record}, {@code field_name}, {@code value})
	 */
	CriteriaInstrument(String name, JsonNode records) {
		this.name = name;
		if (records == null || !records.isArray()) {
			return;
		}

		// 1. Individuo i gruppi attivi (prefissi con flag *_present = "1")
		Set<String> activePrefixes = new HashSet<>();
		for (JsonNode r : records) {
			String fieldName = getText(r, "field_name");
			if (fieldName.endsWith(PRESENT_SUFFIX) && PRESENT_FLAG.equals(getText(r, "value"))) {
				activePrefixes.add(fieldName.substring(0, fieldName.length() - PRESENT_SUFFIX.length()));
			}
		}

		// 2. Costruisco i field dei criteri dei gruppi attivi, senza duplicati e nell'ordine di arrivo
		Map<String, Field> byName = new LinkedHashMap<>();
		for (JsonNode r : records) {
			String fieldName = getText(r, "field_name");
			String value = getText(r, "value");

			if (fieldName.isBlank() || value.isBlank() || fieldName.endsWith(PRESENT_SUFFIX)) {
				continue;
			}
			int underscore = fieldName.indexOf('_');
			if (underscore <= 0 || !activePrefixes.contains(fieldName.substring(0, underscore))) {
				continue;
			}
			byName.putIfAbsent(fieldName, buildField(fieldName, value));
		}
		this.fields.addAll(byName.values());
	}

	/**
	 * Crea il {@link Field} di un singolo criterio.
	 */
	private Field buildField(String fieldName, String label) {
		return new Field.FieldBuilder()
				.fieldName(fieldName)
				.formName(this.name)
				.fieldType(FIELD_TYPE)
				.fieldLabel(label)
				.build();
	}

	/** Legge il testo di un attributo del nodo; stringa vuota se assente o null. */
	private static String getText(JsonNode node, String key) {
		if (node == null || !node.has(key) || node.get(key).isNull()) {
			return "";
		}
		return node.get(key).asText().trim();
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public List<Field> getFields() {
		return this.fields;
	}

	@Override
	public String toString() {
		return "Instrument :   ***  %s  ***;%n %s".formatted(getName(), fields);
	}
} // end class

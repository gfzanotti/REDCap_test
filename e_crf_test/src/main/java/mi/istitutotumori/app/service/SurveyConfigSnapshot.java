package mi.istitutotumori.app.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import mi.istitutotumori.apiredcap.ApiService;


/**
 * Estrazione UNICA dei valori di configurazione di tutte le survey dal progetto sorgente.
 * <p>
 * Contiene:
 * <ul>
 *   <li>il record (export flat, tutti gli instrument) con i valori delle survey, già privato
 *       dei valori dell'instrument {@value #LAB_SURVEY};</li>
 *   <li>la mappa "campo -> instrument" (dal data dictionary del progetto sorgente), necessaria
 *       per sapere a quale survey appartiene ciascun valore estratto.</li>
 * </ul>
 * Viene creato una sola volta per esecuzione e poi riutilizzato da tutte le procedure.
 */
final class SurveyConfigSnapshot {

	/** Instrument escluso dall'estrazione (i suoi valori NON vengono usati). */
	static final String LAB_SURVEY = "survey_lab_data";

	/** Lunghezza massima del nome di una variabile in REDCap. */
	static final int MAX_FIELD_NAME_LENGTH = 26;

	private static final String RECORD_ID = "record_id";

	/** Record flat: chiave = Variable / Field Name (checkbox: "campo___opzione"), valore = testo. */
	private final JsonNode record;
	/** Campo base (senza suffisso "___opzione") -> form_name dell'instrument. */
	private final Map<String, String> formByField;

	private SurveyConfigSnapshot(JsonNode record, Map<String, String> formByField) {
		this.record = record;
		this.formByField = formByField;
	}

	/**
	 * Esegue l'estrazione (una sola chiamata per il record e una per i metadata).
	 *
	 * @param recordId record da estrarre dal progetto sorgente
	 * @throws IOException in caso di errore di comunicazione con l'API
	 * @throws IllegalArgumentException se il record non esiste
	 */
	static SurveyConfigSnapshot fetch(String recordId) throws IOException {
		JsonNode record = ApiService.getSurveyRecord(recordId, null);
		if (record == null || !record.isObject() || record.size() == 0) {
			throw new IllegalArgumentException("Record non trovato nel progetto sorgente: " + recordId);
		}

		Map<String, String> formByField = new HashMap<>();
		for (JsonNode field : ApiService.getSurveyMetadataAll()) {
			formByField.put(field.path("field_name").asText(), field.path("form_name").asText());
		}
		return new SurveyConfigSnapshot(record, formByField);
	}

	/** @return form_name del campo, oppure {@code null} se il campo non appartiene a nessun instrument. */
	String formOf(String key) {
		int idx = key.indexOf("___");
		String base = idx > 0 ? key.substring(0, idx) : key;
		return formByField.get(base);
	}

	/** @return true se il progetto sorgente contiene l'instrument indicato (presenza dei valori estratti). */
	boolean hasSurvey(String form) {
		return fieldsOfForm(form).size() > 0;
	}

	/** @return i valori estratti dei soli campi dell'instrument indicato (oggetto flat). */
	ObjectNode fieldsOfForm(String form) {
		ObjectNode result = JsonNodeFactory.instance.objectNode();
		Iterator<Map.Entry<String, JsonNode>> it = record.fields();
		while (it.hasNext()) {
			Map.Entry<String, JsonNode> entry = it.next();
			if (form.equals(formOf(entry.getKey()))) {
				result.set(entry.getKey(), entry.getValue());
			}
		}
		return result;
	}

	/**
	 * @return i valori dell'instrument indicato nel formato EAV ({@code field_name} / {@code value}),
	 *         richiesto dalla logica dei criteri.
	 */
	ArrayNode fieldsOfFormAsEav(String form) {
		ArrayNode rows = JsonNodeFactory.instance.arrayNode();
		fieldsOfForm(form).fields().forEachRemaining(entry -> {
			ObjectNode row = JsonNodeFactory.instance.objectNode();
			row.put("field_name", entry.getKey());
			row.put("value", entry.getValue().asText(""));
			rows.add(row);
		});
		return rows;
	}

	/**
	 * Nomi delle variabili da inserire nell'instrument di configurazione: tutti i valori estratti
	 * appartenenti a un instrument del progetto, ESCLUSO {@value #LAB_SURVEY} e il record_id.
	 * I nomi sono normalizzati (vedi {@link #normalize(String)}), privi di doppioni e con al
	 * massimo {@value #MAX_FIELD_NAME_LENGTH} caratteri (le variabili più lunghe sono in
	 * {@link #fieldNamesTooLong()}).
	 */
	List<String> configurationFieldNames() {
		List<String> names = new ArrayList<>();
		for (String name : normalizedConfigurationNames()) {
			if (name.length() <= MAX_FIELD_NAME_LENGTH) {
				names.add(name);
			}
		}
		return names;
	}

	/** @return le variabili di configurazione (normalizzate) eliminate perché più lunghe di {@value #MAX_FIELD_NAME_LENGTH} caratteri. */
	List<String> fieldNamesTooLong() {
		List<String> names = new ArrayList<>();
		for (String name : normalizedConfigurationNames()) {
			if (name.length() > MAX_FIELD_NAME_LENGTH) {
				names.add(name);
			}
		}
		return names;
	}

	/**
	 * Nomi normalizzati e senza doppioni (ordine di apparizione nel record), esclusi
	 * {@value #LAB_SURVEY} e record_id.
	 */
	private Set<String> normalizedConfigurationNames() {
		Set<String> names = new LinkedHashSet<>();
		record.fieldNames().forEachRemaining(key -> {
			String form = formOf(key);
			if (form != null && !form.equals(LAB_SURVEY)) {
				String name = normalize(key);
				if (!RECORD_ID.equals(name)) {
					names.add(name);
				}
			}
		});
		return names;
	}

	/**
	 * Rende il nome compatibile con REDCap: REDCap non ammette il triplo underscore ("___"),
	 * usato per i checkbox ("campo___opzione"), quindi viene sostituito con un singolo "_".
	 */
	static String normalize(String key) {
		return key.replace("___", "_");
	}
}
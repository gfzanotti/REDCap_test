package mi.istitutotumori.apiredcap;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Facade delle chiamate API REDCap usate dal progetto.
 * <p>
 * Responsabilità:
 * <ul>
 *   <li>costruire le richieste tramite i factory delle classi {@link ApiRecord},
 *       {@link ApiMetaData}, {@link ApiUserRights};</li>
 *   <li>validare le risposte: corpo vuoto, status HTTP non 2xx (dal {@code doPost()}) e
 *       messaggi {@code {"error": ...}} di REDCap (KB RC-API-01 §7.2);</li>
 *   <li>mantenere una cache di lettura, invalidata dopo ogni import di metadata.</li>
 * </ul>
 */
public final class ApiService {

	private static final ObjectMapper mapper = new ObjectMapper();
	private static final String FORMAT_JSON = "json";

	/** Cache thread-safe; le chiavi sono costruite con prefissi per non collidere tra metodi. */
	private static final Map<String, JsonNode> recordCache = new ConcurrentHashMap<>();
	private static final Map<String, JsonNode> metaCache = new ConcurrentHashMap<>();

	/**
	 * Export Records in formato <b>flat</b> per un singolo record/instrument (survey).
	 * REDCap restituisce un array con una sola riga: viene restituita la riga (oggetto JSON).
	 *
	 * @param recordId identificativo del record
	 * @param form variable name dell'instrument
	 * @return JsonNode oggetto con i valori del record (vuoto se il record non esiste)
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static JsonNode getSurveyRecord(String recordId, String form) throws IOException {
		String key = "FLAT:" + recordId + ":" + form;
		JsonNode cached = recordCache.get(key);
		if (cached != null) {
			return cached;
		}
		ApiRecord surveyRecord = ApiRecord.surveyRecord(recordId, form);
		JsonNode result = firstRow(parseJson(surveyRecord.doPost()));
		recordCache.put(key, result);
		return result;
	}

	/**
	 * Export Records in formato <b>EAV</b> (array di righe {@code record / field_name / value}),
	 * richiesto dallo strumento "Criteria".
	 *
	 * @param recordId identificativo del record
	 * @param form variable name dell'instrument
	 * @return JsonNode array EAV
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static JsonNode getSurveyRecordEav(String recordId, String form) throws IOException {
		String key = "EAV:" + recordId + ":" + form;
		JsonNode cached = recordCache.get(key);
		if (cached != null) {
			return cached;
		}
		ApiRecord surveyRecord = ApiRecord.surveyRecordEav(recordId, form);
		JsonNode result = parseJson(surveyRecord.doPost());
		recordCache.put(key, result);
		return result;
	}

	/**
	 * Data Dictionary (metadata) di un instrument delle survey.
	 * @param form variable name dell'instrument
	 * @return JsonNode con i metadata REDCap
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static JsonNode getSurveyMetadata(String form) throws IOException {
		String key = "SURVEY_META:" + form;
		JsonNode cached = metaCache.get(key);
		if (cached != null) {
			return cached;
		}
		JsonNode result = parseJson(ApiMetaData.surveyMetaData(form).doPost());
		metaCache.put(key, result);
		return result;
	}

	/**
	 * Data Dictionary di tutti gli instrument del progetto "Survey eCRF" (cachato).
	 * @return JsonNode array con i metadata di tutti i campi
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static JsonNode getSurveyMetadataAll() throws IOException {
		String key = "SURVEY_META:ALL";
		JsonNode cached = metaCache.get(key);
		if (cached != null) {
			return cached;
		}
		JsonNode result = parseJson(ApiMetaData.surveyMetaDataAll().doPost());
		metaCache.put(key, result);
		return result;
	}

	/**
	 * Data Dictionary completo del progetto Standard "eCRF tools" (non cachato).
	 * @return JsonNode Data Dictionary completo
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static JsonNode getStandardToolsMetadata() throws IOException {
		return parseJson(ApiMetaData.standardToolsMetaData().doPost());
	}

	/**
	 * Export Instruments del progetto "Survey eCRF": restituisce i nomi (instrument_name).
	 * @return List&lt;String&gt; con i nomi degli instrument del progetto
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static List<String> getSurveyInstrumentNames() throws IOException {
		JsonNode result = parseJson(ApiMetaData.surveyInstrumentList().doPost());
		List<String> names = new ArrayList<>();
		if (result.isArray()) {
			for (JsonNode node : result) {
				JsonNode nameNode = node.get("instrument_name");
				if (nameNode != null) {
					names.add(nameNode.asText());
				}
			}
		}
		return names;
	}

	/**
	 * Export User Roles ({@code content=userRole}) o Export Users.
	 * @param content tipo di contenuto (es. {@code userRole})
	 * @param token token del progetto; vuoto per il progetto "eCRF tools"
	 * @return JsonNode con i ruoli/utenti
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static JsonNode getUserRights(String content, String token) throws IOException {
		return parseJson(ApiUserRights.userRights(content, token).doPost());
	}

	/**
	 * Export Metadata/Instrument generico.
	 * @param token token API del progetto
	 * @param format {@code json} o {@code csv}
	 * @param returnFormat formato dei messaggi di errore
	 * @param fields eventuale field
	 * @param forms eventuale instrument
	 * @return {@link JsonNode} se {@code format=json}, {@link String} se {@code format=csv}
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static Object getMetadata(String token, String format, String returnFormat, String fields, String forms)
			throws IOException {
		String response = new ApiMetaData(token, format, returnFormat, fields, forms).doPost();

		switch (format) {
		case "csv":
			checkBody(response);
			return response;
		case FORMAT_JSON:
			return parseJson(response);
		default:
			throw new IllegalArgumentException("Unsupported format: " + format);
		}
	}

	/**
	 * Import Metadata (data dictionary). Dopo l'import la cache dei metadata viene svuotata.
	 * @param token token API del progetto di destinazione
	 * @param format formato del payload {@code data}
	 * @param data payload da importare
	 * @return corpo della risposta REDCap (es. {@code {"count": N}})
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static String setMetadata(String token, String format, String data) throws IOException {
		String response = new ApiMetaData(token, format, data).doPost();
		metaCache.clear();
		return checkImportResponse(response, format);
	}

	/**
	 * Import Records ({@code content=record, action=import}). Dopo l'import la cache dei record
	 * viene svuotata.
	 * @param token token API del progetto di destinazione
	 * @param format formato del payload {@code data} (es. {@code json})
	 * @param data payload con i record da importare
	 * @return corpo della risposta REDCap (es. {@code {"count": N}})
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static String setRecord(String token, String format, String data) throws IOException {
		String response = ApiRecord.importRecords(token, format, data).doPost();
		recordCache.clear();
		return checkImportResponse(response, format);
	}

	/**
	 * Import User Roles ({@code action=import}).
	 * @param token token API del progetto di destinazione
	 * @param content tipo di contenuto (es. {@code userRole})
	 * @param format formato del payload {@code data}
	 * @param data payload con i ruoli da importare
	 * @param returnFormat formato dei messaggi di errore
	 * @return corpo della risposta REDCap
	 * @throws IOException in caso di errore HTTP o di risposta REDCap con {@code error}
	 */
	public static String setUserRole(String token, String content, String format, String data, String returnFormat)
			throws IOException {
		String response = new ApiUserRights(token, content, format, data, returnFormat).doPost();
		return checkImportResponse(response, format);
	}

	/* ---------------- helper di validazione ---------------- */

	/** Corpo vuoto o nullo -> IOException. */
	private static String checkBody(String response) throws IOException {
		if (response == null || response.isEmpty()) {
			throw new IOException("Empty response from API");
		}
		return response;
	}

	/** Parse JSON e verifica che non sia un messaggio {@code {"error": ...}} di REDCap. */
	private static JsonNode parseJson(String response) throws IOException {
		JsonNode node = mapper.readTree(checkBody(response));
		if (node.isObject() && node.has("error")) {
			throw new IOException("Errore REDCap: " + node.get("error").asText());
		}
		return node;
	}

	/** Risposta di import: controllo corpo e, se JSON, controllo errore REDCap. */
	private static String checkImportResponse(String response, String format) throws IOException {
		checkBody(response);
		if (FORMAT_JSON.equals(format)) {
			parseJson(response);
		}
		return response;
	}

	/** REDCap (format=json, type=flat) restituisce un array con un solo record: estraggo la riga. */
	private static JsonNode firstRow(JsonNode node) {
		if (node.isArray()) {
			return node.size() > 0 ? node.get(0) : mapper.createObjectNode();
		}
		return node;
	}
} // END class

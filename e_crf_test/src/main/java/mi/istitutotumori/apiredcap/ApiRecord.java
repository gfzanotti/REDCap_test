package mi.istitutotumori.apiredcap;

import mi.istitutotumori.e_crf.utils.YamlConfig;

/**
 * Chiamata REDCap "Export Records" ({@code content=record}, {@code action=export}).
 * <p>
 * Due modalità (parametro {@code type}, vedi KB RC-API-01 §6):
 * <ul>
 *   <li>{@code flat}: una riga per record (usata per il riepilogo delle survey);</li>
 *   <li>{@code eav}: una riga per campo ({@code record}, {@code field_name}, {@code value}),
 *       usata dallo strumento "Criteria".</li>
 * </ul>
 * Il token è quello del progetto "TEST_Survey" letto da config.yml.
 */
class ApiRecord extends AbstractApiRedcap {

	private static final String CONTENT_RECORD = DEFAULT_CONTENT;
	private static final String ACTION_EXPORT = DEFAULT_ACTION;
	private static final String ACTION_IMPORT = "import";

	/**
	 * Costruttore generale per Export/Import Records con tutti i parametri esplicitati.
	 *
	 * @param token token API del progetto
	 * @param action {@code export} oppure {@code import}
	 * @param records identificativo del record
	 * @param forms variable name dell'instrument
	 * @param format formato della richiesta/risposta (es. {@code json})
	 * @param data payload per l'import (null per l'export)
	 * @param type {@code flat} oppure {@code eav} (null per l'import)
	 */
	private ApiRecord(String token, String action, String records, String forms, String format, String data,
			String type) {
		super(token,
				CONTENT_RECORD,
				action,
				format,
				data,
				type,
				DEFAULT_CSV_DELIMITER,
				records,
				null,                       // fields: tutti i campi dell'instrument
				forms,
				DEFAULT_RAW_OR_LABEL,
				DEFAULT_EXPORT_CHECKBOX_LABEL,
				DEFAULT_RAW_OR_LABEL_HEADERS,
				DEFAULT_EXPORT_SURVEY_FIELDS,
				DEFAULT_EXPORT_DATA_ACCESS_GROUPS,
				DEFAULT_RETURN_FORMAT);
	}

	/**
	 * Factory per estrarre il record delle survey in formato <b>flat</b> (una riga per record).
	 * @param recordId identificativo del record
	 * @param form variable name dell'instrument
	 * @return oggetto ApiRecord
	 */
	static ApiRecord surveyRecord(String recordId, String form) {
		return new ApiRecord(YamlConfig.getToken(YamlConfig.PROGETTO_SURVEY), ACTION_EXPORT, recordId, form,
				DEFAULT_FORMAT, null, DEFAULT_TYPE);
	}

	/**
	 * Factory per Import Records ({@code action=import}): inserisce/aggiorna i valori dei record.
	 * @param token token API del progetto di destinazione
	 * @param format formato del payload {@code data} (es. {@code json})
	 * @param data payload con i record da importare
	 * @return oggetto ApiRecord pronto per l'esecuzione della chiamata
	 */
	static ApiRecord importRecords(String token, String format, String data) {
		return new ApiRecord(token, ACTION_IMPORT, null, null, format, data, null);
	}

	/**
	 * Factory per estrarre il record delle survey in formato <b>EAV</b> (una riga per campo),
	 * usato dallo strumento "Criteria".
	 * @param recordId identificativo del record
	 * @param form variable name dell'instrument
	 * @return oggetto ApiRecord con {@code type=eav}
	 */
	static ApiRecord surveyRecordEav(String recordId, String form) {
		return new ApiRecord(YamlConfig.getToken(YamlConfig.PROGETTO_SURVEY), ACTION_EXPORT, recordId, form,
				DEFAULT_FORMAT, null, "eav");
	}
}

package mi.istitutotumori.apiredcap;

import mi.istitutotumori.e_crf.utils.YamlConfig;

/**
 * Chiamate REDCap di tipo <b>metadata</b> / <b>instrument</b>:
 * <ul>
 *   <li>Export Metadata (Data Dictionary): {@code content=metadata}, {@code action=export};</li>
 *   <li>Import Metadata (Data Dictionary): {@code content=metadata}, {@code action=import}, {@code data};</li>
 *   <li>Export Instruments: {@code content=instrument}.</li>
 * </ul>
 * Tutti i parametri sono passati esplicitamente ai costruttori (nessuna dipendenza dai campi statici
 * della superclasse). Il token viene letto da config.yml tramite il nome del progetto.
 */
class ApiMetaData extends AbstractApiRedcap {

	private static final String CONTENT_METADATA = "metadata";
	private static final String CONTENT_INSTRUMENT = "instrument";
	private static final String ACTION_EXPORT = DEFAULT_ACTION;
	private static final String ACTION_IMPORT = "import";

	/**
	 * Costruttore generale con tutti i parametri usati dalle chiamate metadata/instrument.
	 * Parametri non usati dalla specifica chiamata devono essere passati come {@code null}.
	 *
	 * @param token token API del progetto
	 * @param content {@code metadata} oppure {@code instrument}
	 * @param action {@code export} / {@code import}
	 * @param format formato della richiesta/risposta (es. {@code json})
	 * @param returnFormat formato dei messaggi di errore restituiti da REDCap
	 * @param fields eventuale singolo field da esportare
	 * @param forms eventuale singolo instrument (variable name) da esportare
	 * @param data payload per l'import (JSON o CSV)
	 */
	private ApiMetaData(String token, String content, String action, String format, String returnFormat,
			String fields, String forms, String data) {
		super(token,
				content,
				action,
				format,
				data,
				null,            // type
				null,            // csvDelimiter
				null,            // records
				fields,
				forms,
				null,            // rawOrLabel
				null,            // exportCheckboxLabel
				null,            // rawOrLabelHeaders
				null,            // exportSurveyFields
				null,            // exportDataAccessGroups
				returnFormat);
	}

	/**
	 * Export Metadata (data dictionary completo o di un solo instrument/field).
	 * Se {@code fields} e {@code forms} sono {@code null} viene esportato tutto il data dictionary.
	 *
	 * @param token token API del progetto
	 * @param format formato della risposta
	 * @param returnFormat formato dei messaggi di errore
	 * @param fields eventuale field
	 * @param forms eventuale instrument
	 */
	ApiMetaData(String token, String format, String returnFormat, String fields, String forms) {
		this(token, CONTENT_METADATA, ACTION_EXPORT, format, returnFormat, fields, forms, null);
	}

	/**
	 * Import Metadata (data dictionary).
	 *
	 * @param token token API del progetto di destinazione
	 * @param format formato del payload {@code data} (es. {@code json} o {@code csv})
	 * @param data payload con il data dictionary da caricare
	 */
	ApiMetaData(String token, String format, String data) {
		this(token, CONTENT_METADATA, ACTION_IMPORT, format, DEFAULT_RETURN_FORMAT, null, null, data);
	}

	/**
	 * Export Instruments ({@code content=instrument}): elenco di nome e label degli instrument.
	 * @param token token API del progetto
	 * @return oggetto {@code ApiMetaData} pronto per l'esecuzione della chiamata
	 */
	private static ApiMetaData instrumentList(String token) {
		return new ApiMetaData(token, CONTENT_INSTRUMENT, ACTION_EXPORT, DEFAULT_FORMAT, DEFAULT_RETURN_FORMAT,
				null, null, null);
	}

	/**
	 * Metodo statico per estrarre l'elenco degli "Instrument" del progetto "Survey eCRF".
	 * @return oggetto {@code ApiMetaData} pronto per l'esecuzione della chiamata
	 */
	static ApiMetaData surveyInstrumentList() {
		return instrumentList(YamlConfig.getToken(YamlConfig.PROGETTO_SURVEY));
	}

	/**
	 * Metodo statico per estrarre solo i "metadata" di un instrument delle survey
	 * (punto di partenza per la costruzione di nuove eCRF).
	 * @param form variable name dell'instrument
	 * @return oggetto ApiMetaData
	 */
	static ApiMetaData surveyMetaData(String form) {
		return new ApiMetaData(YamlConfig.getToken(YamlConfig.PROGETTO_SURVEY), DEFAULT_FORMAT,
				DEFAULT_RETURN_FORMAT, null, form);
	}

	/**
	 * Metodo statico per estrarre il data dictionary di TUTTI gli instrument del progetto "Survey eCRF"
	 * (serve per associare ogni campo al proprio instrument).
	 * @return oggetto {@code ApiMetaData} pronto per l'esecuzione della chiamata
	 */
	static ApiMetaData surveyMetaDataAll() {
		return new ApiMetaData(YamlConfig.getToken(YamlConfig.PROGETTO_SURVEY), DEFAULT_FORMAT,
				DEFAULT_RETURN_FORMAT, null, null);
	}

	/**
	 * Metodo statico per estrarre il data dictionary completo del progetto "eCRF tools".
	 * @return oggetto {@code ApiMetaData} pronto per l'esecuzione della chiamata
	 */
	static ApiMetaData standardToolsMetaData() {
		return new ApiMetaData(YamlConfig.getToken(YamlConfig.PROGETTO_ECRF_TOOLS), DEFAULT_FORMAT,
				DEFAULT_RETURN_FORMAT, null, null);
	}
} // end class

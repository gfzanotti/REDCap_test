package mi.istitutotumori.apiredcap;

import mi.istitutotumori.e_crf.utils.YamlConfig;

/**
 * Chiamate REDCap per la gestione dei diritti utente / ruoli ({@code content=userRole} o {@code user}).
 * <ul>
 *   <li>Export: {@code action} omessa, risposta in {@code format};</li>
 *   <li>Import: {@code action=import} con {@code data} valorizzato.</li>
 * </ul>
 * Se il token non è indicato viene usato quello del progetto Standard "eCRF tools" (config.yml).
 */
public class ApiUserRights extends AbstractApiRedcap {

	private static final String ACTION_IMPORT = "import";

	/**
	 * Costruttore generale.
	 * @param token token API del progetto REDCap
	 * @param content tipo di contenuto (es. {@code userRole}, {@code user})
	 * @param action {@code null} per l'export, {@code import} per l'import
	 * @param format formato della richiesta/risposta
	 * @param returnFormat formato dei messaggi di errore
	 * @param data payload per l'import, {@code null} per l'export
	 */
	private ApiUserRights(String token, String content, String action, String format, String returnFormat, String data) {
		super(token,
				content,
				action,
				format,
				data,
				null,            // type
				null,            // csvDelimiter
				null,            // records
				null,            // fields
				null,            // forms
				null,            // rawOrLabel
				null,            // exportCheckboxLabel
				null,            // rawOrLabelHeaders
				null,            // exportSurveyFields
				null,            // exportDataAccessGroups
				returnFormat);
	}

	/**
	 * Costruttore per import/export: con {@code data} valorizzato la richiesta è un import
	 * ({@code action=import}), altrimenti è un export.
	 * @param token token API del progetto REDCap
	 * @param content tipo di contenuto
	 * @param format formato della richiesta/risposta
	 * @param data payload per l'import, {@code null} per l'export
	 * @param returnFormat formato dei messaggi di errore
	 */
	ApiUserRights(String token, String content, String format, String data, String returnFormat) {
		this(token, content, data != null ? ACTION_IMPORT : null, format, returnFormat, data);
	}

	/**
	 * Export dei "user rights" / ruoli. Se il token è vuoto usa il progetto "eCRF tools".
	 * @param content tipo di contenuto richiesto (es. {@code userRole})
	 * @param token token API del progetto; {@code null} o vuoto per il default
	 * @return oggetto {@code ApiUserRights} pronto per l'esecuzione della chiamata
	 */
	static ApiUserRights userRights(String content, String token) {
		String tokenProgetto = (token == null || token.isBlank())
				? YamlConfig.getToken(YamlConfig.PROGETTO_ECRF_TOOLS)
				: token;
		return new ApiUserRights(tokenProgetto, content, null, DEFAULT_FORMAT, DEFAULT_RETURN_FORMAT, null);
	}
}

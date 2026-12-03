package mi.istitutotumori.apiredcap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.http.NameValuePair;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;

import mi.istitutotumori.e_crf.utils.YamlConfig;

/**
 * Classe astratta base per le chiamate alle API REDCap.
 * <p>
 * Gestisce in modo centralizzato:
 * <ul>
 *   <li>la costruzione della lista di parametri {@code name=value} (i parametri {@code null}
 *       vengono omessi);</li>
 *   <li>la richiesta HTTP POST verso l'endpoint configurato in {@code config.yml}
 *       (chiave {@code redcap_api_url}), con verifica SSL di default;</li>
 *   <li>il controllo dello status HTTP: risposte non 2xx generano {@link IOException}
 *       (vedi KB RC-API-01 §7.1).</li>
 * </ul>
 * Ogni istanza è <b>monouso</b>: {@link #doPost()} va chiamato una sola volta.
 *
 * @author Gianfranco Zanotti
 */
abstract class AbstractApiRedcap {

	/** URL di fallback usato solo se la chiave {@code redcap_api_url} manca in config.yml. */
	private static final String DEFAULT_API_URL = "http://ad_ognuno_il_suo.it/api/";

	/** Valori di default dei parametri (costanti: non modificabili a runtime). */
	protected static final String DEFAULT_CONTENT = "record";
	protected static final String DEFAULT_ACTION = "export";
	protected static final String DEFAULT_FORMAT = "json";
	protected static final String DEFAULT_TYPE = "flat";
	protected static final String DEFAULT_CSV_DELIMITER = "";
	protected static final String DEFAULT_RAW_OR_LABEL = "raw";
	protected static final String DEFAULT_EXPORT_CHECKBOX_LABEL = "false";
	protected static final String DEFAULT_RAW_OR_LABEL_HEADERS = "raw";
	protected static final String DEFAULT_EXPORT_SURVEY_FIELDS = "false";
	protected static final String DEFAULT_EXPORT_DATA_ACCESS_GROUPS = "false";
	protected static final String DEFAULT_RETURN_FORMAT = "json";

	private final List<NameValuePair> params;
	private final HttpPost post;

	/**
	 * Costruttore con tutti i parametri previsti dalle API REDCap. Ogni parametro non
	 * {@code null} viene aggiunto alla richiesta POST; quelli {@code null} vengono omessi.
	 *
	 * @param token token di autenticazione API del progetto REDCap
	 * @param content tipo di contenuto (es. {@code record}, {@code metadata}, {@code userRole})
	 * @param action azione (es. {@code export}, {@code import}); omessa se {@code null}
	 * @param format formato della risposta (es. {@code json}, {@code csv})
	 * @param data payload dei dati da importare
	 * @param type struttura dei dati (es. {@code flat}, {@code eav}) per Export Records
	 * @param csvDelimiter delimitatore da usare quando {@code format=csv}
	 * @param records identificativo del singolo record da esportare
	 * @param fields nome di un singolo field da includere
	 * @param forms nome di un singolo instrument (variable name) da includere
	 * @param rawOrLabel valori "raw" o "label"
	 * @param exportCheckboxLabel esportare la label delle checkbox invece del valore raw
	 * @param rawOrLabelHeaders intestazioni "raw" o "label"
	 * @param exportSurveyFields includere i campi di sistema delle survey
	 * @param exportDataAccessGroups includere l'informazione sui Data Access Group
	 * @param returnFormat formato dei messaggi di errore restituiti da REDCap
	 */
	protected AbstractApiRedcap(String token,
			String content,
			String action,
			String format,
			String data,
			String type,
			String csvDelimiter,
			String records,
			String fields,
			String forms,
			String rawOrLabel,
			String exportCheckboxLabel,
			String rawOrLabelHeaders,
			String exportSurveyFields,
			String exportDataAccessGroups,
			String returnFormat) {

		params = new ArrayList<>();
		addParam("token", token);
		addParam("content", content);
		addParam("action", action);
		addParam("format", format);
		addParam("data", data);
		addParam("type", type);
		addParam("csvDelimiter", csvDelimiter);
		addParam("records[0]", records);
		addParam("fields[0]", fields);
		addFormsParams(forms);
		addParam("rawOrLabel", rawOrLabel);
		addParam("exportCheckboxLabel", exportCheckboxLabel);
		addParam("rawOrLabelHeaders", rawOrLabelHeaders);
		addParam("exportSurveyFields", exportSurveyFields);
		addParam("exportDataAccessGroups", exportDataAccessGroups);
		addParam("returnFormat", returnFormat);

		post = new HttpPost(resolveApiUrl());
		post.setHeader("Content-Type", "application/x-www-form-urlencoded");
		post.setEntity(new UrlEncodedFormEntity(params, StandardCharsets.UTF_8));
	}

	private void addParam(String name, String value) {
		if (value != null) {
			params.add(new BasicNameValuePair(name, value));
		}
	}

	/**
	 * Aggiunge i form come array REDCap ({@code forms[0]=a&forms[1]=b...}) a partire da
	 * una lista di variable name separata da virgole.
	 */
	private void addFormsParams(String forms) {
		if (forms == null) {
			return;
		}
		int index = 0;
		for (String name : forms.split(",")) {
			String trimmed = name.trim();
			if (!trimmed.isEmpty()) {
				addParam("forms[" + index++ + "]", trimmed);
			}
		}
	}

	/** URL dell'endpoint da config.yml; con avviso se il protocollo non è HTTPS. */
	private static String resolveApiUrl() {
		String url = YamlConfig.getApiUrl();
		if (url == null || url.isBlank()) {
			url = DEFAULT_API_URL;
		}
		if (!url.startsWith("https://")) {
			System.out.println("### ATTENZIONE: endpoint REDCap non HTTPS (" + url + "): il token viaggia in chiaro");
		}
		return url;
	}

	/**
	 * Esegue la richiesta HTTP POST e restituisce il corpo della risposta.
	 * Le risorse HTTP (client e response) vengono chiuse al termine.
	 *
	 * @return corpo della risposta REDCap (JSON, CSV o XML a seconda di {@code format})
	 * @throws IOException se la richiesta fallisce o REDCap risponde con uno status non 2xx
	 */
	String doPost() throws IOException {
		// log senza token e senza payload (che può contenere dati dei pazienti)
		System.out.printf("### REDCap API  content=%s  action=%s  format=%s%n",
				valueOf("content"), valueOf("action"), valueOf("format"));

		try (CloseableHttpClient client = HttpClientBuilder.create().build();
				CloseableHttpResponse resp = client.execute(post)) {

			int status = resp.getStatusLine().getStatusCode();
			String body = resp.getEntity() != null
					? EntityUtils.toString(resp.getEntity(), StandardCharsets.UTF_8)
					: "";
			System.out.printf("### REDCap API  HTTP %d%n", status);

			if (status < 200 || status > 299) {
				throw new IOException("Errore HTTP REDCap " + status + ": " + body);
			}
			return body;
		}
	}

	/** Valore di un parametro già inserito (usato solo per il log). */
	private String valueOf(String name) {
		for (NameValuePair p : params) {
			if (p.getName().equals(name)) {
				return p.getValue();
			}
		}
		return null;
	}
} // end Class

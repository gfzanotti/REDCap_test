package mi.istitutotumori.app.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;

import mi.istitutotumori.apiredcap.ApiService;
import mi.istitutotumori.app.controller.StandardController;
import mi.istitutotumori.e_crf.AbstractInstrument;
import mi.istitutotumori.e_crf.InstrumentFactory;
import mi.istitutotumori.e_crf.InstrumentsProj;
import mi.istitutotumori.e_crf.InstrumentsProjBuilder;
import mi.istitutotumori.e_crf.sanitize.SanitizerApi;
import mi.istitutotumori.e_crf.utils.YamlConfig;

class StandardRunnerService extends BaseRunnerService implements SanitizerApi {

	/** Survey di inclusione: genera l'instrument "Criteria" con i soli criteri di inclusione (ic_*). */
	static final String SURVEY_INCLUSION = "survey_inclusion_criteria";
	/** Survey di esclusione: genera l'instrument "Criteria" con i soli criteri di esclusione (ec_*). */
	static final String SURVEY_EXCLUSION = "survey_exclusion_criteria";
	/** Nome (Form Name) dell'instrument Criteria. */
	static final String CRITERIA_INSTRUMENT_NAME = "Criteria";
	/** Chiave di config.yml con il nome (Form Name) dell'instrument di configurazione delle survey. */
	static final String KEY_CONFIG_INSTRUMENT = "import_config_instrument";
	/** Gruppo 1 (checkbox): survey della procedura standard. */
	static final List<String> SURVEY_STANDARD_GROUP = List.of("survey_strumento_standard", "survey_questionnaires");
	/** Gruppo 2 (checkbox): survey della procedura criteri. */
	static final List<String> SURVEY_CRITERIA_GROUP = List.of(SURVEY_INCLUSION, SURVEY_EXCLUSION);

	private static final Logger returnApi = LogManager.getLogger("returnApiLogger");
	private StandardController.StandardParameters params;
	List<String> listUserRole = new ArrayList<>();

	public StandardRunnerService(StandardController.StandardParameters params){
		this.params = params;
		
		/**
		 * 25.04.2026
		 * aggiungo il codice per inserire i ruoli utente
		 * cerco di evitare di andarli a ricopiare in un progetto "sensibile"
		 * construendo una lista di token da evitare (letti da config.yml -> progetti_protetti)
		 */	
		String targetToken = getToken();
		Set<String> valoriProibiti = YamlConfig.getTokenProgettiProtetti();
		if (params.userRole != null && !valoriProibiti.contains(targetToken)) {
			JsonNode dataFromTools = null;
			JsonNode actualProjData = null;
			try {
				// sorgente: progetto "TEST_Tools" (token "" -> eCRF tools)
				dataFromTools = ApiService.getUserRights("userRole", "");
				// destinazione: progetto scelto dall'utente o progetto di default (testGian_1)
				actualProjData = ApiService.getUserRights("userRole", targetToken);
			} catch (Exception e) {
				e.printStackTrace();
			}

			if (dataFromTools instanceof ArrayNode src && actualProjData instanceof ArrayNode dst) {
				try {
					String send = RunnerServiceHelper.serializeDiffById(src, dst);
					if (!"[]".equals(send)) {
						ApiService.setUserRole(targetToken, "userRole", "json", send, "json");
					}
				} catch (IOException e) {
					e.printStackTrace();
				}

				// creo la lista degli "user_role" presenti nel progetto di destinazione
				for (JsonNode element : dst) {
					String value_1 = element.path("unique_role_name").asText();
					String value_2 = element.path("role_label").asText();
					listUserRole.add(value_1 + " : " + value_2);
				}
			}
		}
	}

	@Override
	protected void validateParameters(TabResult result) {
		if (params.recordId == null || params.recordId.isEmpty()) {
			result.error = "IL RECORD_ID è obbligatorio";
			return;
		}

		if (params.comboSceltaProgetto == null || params.comboSceltaProgetto.isBlank()) {
			result.error = "DEVI scegliere cosa vuoi fare!";
			return;
		}
	}

	/** @return true se la survey selezionata è una delle due survey dei criteri */
	private boolean isCriteriaSurvey() {
		return SURVEY_INCLUSION.equals(params.surveyName) || SURVEY_EXCLUSION.equals(params.surveyName);
	}

	@Override
	protected InstrumentsProj buildInstruments() throws Exception {
		if (params.isGroupMode()) {
			return buildGroupInstruments();
		}

		if (isCriteriaSurvey()) {
			return buildCriteriaInstruments();
		}

		// Legge il record della survey (stesso meccanismo in precedenza usato solo dal TAB QoL):
		// gli Instrument del progetto vengono determinati dai dati del record, non più da CheckBox statiche.
		JsonNode surveyJson = ApiService.getSurveyRecord(params.recordId, params.surveyName);

		// Estrae i nomi degli instrument selezionati nella survey
		List<String> instrumentNames = extractInstrumentNames(surveyJson);

		// Ottenere metadata degli strumenti standard
		JsonNode jsonMetadataStd = ApiService.getStandardToolsMetadata();

		returnApi.info("***  JsonNode Tools Standard  ***");
		if (jsonMetadataStd != null && returnApi.isInfoEnabled()) {
			returnApi.info("%s%n".formatted(jsonMetadataStd.toPrettyString()));
		}

		// Usare il Builder di InstrumentsProj
		InstrumentsProjBuilder builder = new InstrumentsProjBuilder();
		
		// creo il primo instrument INIT
		builder.addInstrument(InstrumentFactory.createInstrument("init", "init"));

		addStandardInstruments(builder, instrumentNames, jsonMetadataStd);

		// Costruire InstrumentsProj
		return builder.build();
	}

	/**
	 * Procedura standard per ciascun instrument indicato: se presente nei metadata degli
	 * strumenti standard viene aggiunto come instrument "standard".
	 */
	private void addStandardInstruments(InstrumentsProjBuilder builder, Collection<String> instrumentNames,
			JsonNode jsonMetadataStd) throws Exception {
		for (String instrumentName : instrumentNames) {
			JsonNode jsonNode = RunnerServiceUtils.filterByForm(jsonMetadataStd, instrumentName);
			if (jsonNode != null && jsonNode.size() > 0) {
				// Usa il metodo addInstrument del builder
				builder.addInstrument("standard", instrumentName, jsonNode);
			}
		}
	}

	/**
	 * Gestione centralizzata (checkbox): UNA sola estrazione dei valori di configurazione dal
	 * progetto sorgente, riutilizzata da:
	 * <ul>
	 *   <li>instrument "configuration survey" (tutti i valori tranne quelli di survey_lab_data);</li>
	 *   <li>gruppo "strumento standard + questionari" (procedura standard, per ogni survey presente);</li>
	 *   <li>gruppo "criteri inclusione/esclusione" (procedura criteri, per ogni survey presente).</li>
	 * </ul>
	 */
	private final List<String> surveyNonTrovate = new ArrayList<>();
	/** Variabili di configurazione eliminate perché più lunghe di 26 caratteri. */
	private final List<String> variabiliTroppoLunghe = new ArrayList<>();
	/** Field_name doppioni eliminati tra gli instrument del progetto. */
	private final List<String> doppioniRimossi = new ArrayList<>();
	/** Instrument non accodati perché tutti i loro field sono già presenti nel progetto di destinazione. */
	private final List<String> strumentiScartati = new ArrayList<>();
	private String riepilogoGruppi = "";

	private InstrumentsProj buildGroupInstruments() throws Exception {
		// 1) estrazione unica
		SurveyConfigSnapshot snapshot = SurveyConfigSnapshot.fetch(params.recordId);

		InstrumentsProjBuilder builder = new InstrumentsProjBuilder();
		builder.addInstrument(InstrumentFactory.createInstrument("init", "init"));

		// 2) instrument di configurazione (nome da config.yml, variabili normalizzate e filtrate)
		String configName = YamlConfig.getString(KEY_CONFIG_INSTRUMENT);
		if (configName == null || configName.isBlank()) {
			throw new IllegalStateException("Chiave mancante in config.yml: " + KEY_CONFIG_INSTRUMENT);
		}
		// Se config.yml contiene la lista dei field name (chiave uguale al nome dell'instrument),
		// l'instrument viene costruito solo con quei field; lista vuota -> comportamento standard.
		List<String> whitelist = YamlConfig.getStringList(configName);
		List<String> configFields = snapshot.configurationFieldNames();
		List<String> tooLong = snapshot.fieldNamesTooLong();
		if (!whitelist.isEmpty()) {
			configFields = configFields.stream().filter(whitelist::contains).toList();
			tooLong = tooLong.stream().filter(whitelist::contains).toList();
		}
		variabiliTroppoLunghe.addAll(tooLong);
		builder.addInstrument(InstrumentFactory.createInstrument("configsurvey", configName, configFields));

		StringBuilder riepilogo = new StringBuilder();

		// 3) gruppo strumento standard + questionari
		if (params.groupStandard) {
			Set<String> instrumentNames = new LinkedHashSet<>();
			for (String survey : SURVEY_STANDARD_GROUP) {
				if (snapshot.hasSurvey(survey)) {
					instrumentNames.addAll(extractInstrumentNames(snapshot.fieldsOfForm(survey)));
					riepilogo.append("  - ").append(survey).append("\n");
				} else {
					surveyNonTrovate.add(survey);
				}
			}
			JsonNode jsonMetadataStd = ApiService.getStandardToolsMetadata();
			addStandardInstruments(builder, instrumentNames, jsonMetadataStd);
		}

		// 4) gruppo criteri inclusione / esclusione
		if (params.groupCriteria) {
			ArrayNode criteriaRows = JsonNodeFactory.instance.arrayNode();
			for (String survey : SURVEY_CRITERIA_GROUP) {
				if (snapshot.hasSurvey(survey)) {
					String group = SURVEY_INCLUSION.equals(survey) ? "ic" : "ec";
					criteriaRows.addAll(filterCriteriaRows(snapshot.fieldsOfFormAsEav(survey), group));
					riepilogo.append("  - ").append(survey).append("\n");
				} else {
					surveyNonTrovate.add(survey);
				}
			}
			AbstractInstrument criteria = InstrumentFactory.createInstrument("criteria", CRITERIA_INSTRUMENT_NAME, criteriaRows);
			if (!criteria.getFields().isEmpty()) {
				builder.addInstrument(criteria);
			}
		}

		riepilogoGruppi = riepilogo.toString();
		return builder.build();
	}


	/**
	 * Costruisce il progetto con il solo instrument "Criteria" relativo alla survey selezionata:
	 * - "survey_inclusion_criteria" -> criteri di inclusione (ic_*)
	 * - "survey_exclusion_criteria" -> criteri di esclusione (ec_*)
	 * Il progetto risultante (INIT + Criteria) viene poi accodato o usato come nuovo progetto
	 * dal flusso comune (processInstrumentMerge / handleOutput).
	 */
	private InstrumentsProj buildCriteriaInstruments() throws Exception {
		String group = SURVEY_INCLUSION.equals(params.surveyName) ? "ic" : "ec";

		// formato EAV: una riga per campo (record, field_name, value)
		JsonNode surveyJson = ApiService.getSurveyRecordEav(params.recordId, params.surveyName);
		// Mantengo solo le righe del gruppo richiesto (ic_* oppure ec_*), flag *_present inclusi
		JsonNode groupRows = filterCriteriaRows(surveyJson, group);

		InstrumentsProjBuilder builder = new InstrumentsProjBuilder();
		builder.addInstrument(InstrumentFactory.createInstrument("init", "init"));

		AbstractInstrument criteria = InstrumentFactory.createInstrument("criteria", CRITERIA_INSTRUMENT_NAME, groupRows);
		if (criteria.getFields().isEmpty()) {
			returnApi.info("Nessun criterio attivo ({}_present) per la survey {}", group, params.surveyName);
		} else {
			builder.addInstrument(criteria);
		}
		return builder.build();
	}

	/**
	 * Restituisce solo le righe dell'export long (field_name / value) il cui field_name
	 * appartiene al gruppo indicato, es. "ic" -> ic_present, ic_1, ic_2, ...
	 */
	private static ArrayNode filterCriteriaRows(JsonNode records, String group) {
		ArrayNode result = JsonNodeFactory.instance.arrayNode();
		if (records == null || !records.isArray()) {
			return result;
		}
		String prefix = group + "_";
		for (JsonNode row : records) {
			if (row.path("field_name").asText("").startsWith(prefix)) {
				result.add(row);
			}
		}
		return result;
	}

	/**
	 * Estrae i nomi degli instrument dal record della survey.
	 *
	 * Generalizza i due meccanismi di estrazione usati in precedenza nei TAB STD e QoL
	 * (vedi TestBuildProjFromSurvey_2):
	 * - campi "checkbox" nella forma "xxx___nomeInstrument" = "1" (stile QoL)
	 * - campi diretti "nomeInstrument" = "1" (stile STD), esclusi i campi "which..."
	 */
	private List<String> extractInstrumentNames(JsonNode response) {
		List<String> fieldsWithValueOne = SanitizerApi.extractFieldsWithValueOne(response);
		Pattern pattern = Pattern.compile("^(?!which).*?___(.+)$");

		return fieldsWithValueOne.stream()
				.map(field -> {
					Matcher matcher = pattern.matcher(field);
					if (matcher.matches()) {
						return matcher.group(1);
					}
					if (field.toLowerCase().startsWith("which")) {
						return null;
					}
					return field;
				})
				.filter(Objects::nonNull)
				.distinct()
				.collect(Collectors.toList());
	}


	@Override
	protected InstrumentsProj processInstrumentMerge(InstrumentsProj instruments) throws Exception{
		String token = getToken();

		// Rimozione dei field_name doppioni tra instrument (REDCap non ammette nomi duplicati)
		rimuoviFieldDuplicati(instruments);

		// Gestione caso "accoda a progetto esistente"
		if ("accoda a progetto esistente".equals(params.comboSceltaProgetto)) {
			RunnerServiceUtils rsu = new RunnerServiceUtils(token, instruments);
			return garantisciRecordIdUnico(mergeEvitandoFieldEsistenti(rsu));
		}

		return garantisciRecordIdUnico(instruments);
	}

	/**
	 * Merge tra progetto esistente e nuovi instrument.
	 * Come nella creazione di un nuovo progetto, gli instrument da accodare hanno la precedenza:
	 * se un field_name è già presente nel progetto esistente (es. ic_* / ec_* presenti nell'instrument
	 * di configurazione creato in precedenza), viene tolto dall'instrument esistente e mantenuto
	 * nel nuovo instrument (es. Criteria). Fanno eccezione i campi di record_id, sempre preservati.
	 * Gli instrument esistenti rimasti senza field vengono scartati.
	 */
	private InstrumentsProj mergeEvitandoFieldEsistenti(RunnerServiceUtils rsu) {
		Set<String> fieldInArrivo = new HashSet<>();
		for (AbstractInstrument inst : rsu.addingProjInsts.getInstruments()) {
			inst.getFields().forEach(field -> fieldInArrivo.add(field.getFieldName()));
		}

		InstrumentsProjBuilder builder = new InstrumentsProjBuilder();
		for (AbstractInstrument inst : rsu.existingProjInsts.getInstruments()) {
			inst.getFields().removeIf(field -> {
				String name = field.getFieldName();
				if (fieldInArrivo.contains(name) && !RECORD_ID.equals(name)) {
					doppioniRimossi.add(name + " (" + inst.getName() + ", sostituito dal nuovo instrument)");
					return true;
				}
				return false;
			});
			if (!inst.getFields().isEmpty()) {
				builder.addInstrument(inst);
			}
		}

		for (AbstractInstrument inst : rsu.addingProjInsts.getInstruments()) {
			if (!inst.getFields().isEmpty()) {
				builder.addInstrument(inst);
			} else {
				strumentiScartati.add(inst.getName());
			}
		}
		return builder.build();
	}

	/**
	 * Elimina i field_name presenti in più instrument del progetto, mantenendo la prima occorrenza.
	 * L'instrument di configurazione viene esaminato per ultimo: è il più generico e quindi
	 * perde i doppioni (es. ic_*, ec_*, adverse_events, sae) a favore di Criteria e degli standard.
	 * I nomi eliminati vengono riportati in {@link #getAdditionalInfo()}.
	 */
	private void rimuoviFieldDuplicati(InstrumentsProj project) {
		String configName = YamlConfig.getString(KEY_CONFIG_INSTRUMENT);
		List<AbstractInstrument> ordinati = new ArrayList<>(project.getInstruments());
		// sort stabile: gli instrument non di configurazione mantengono l'ordine originale
		ordinati.sort(Comparator.comparingInt(i -> Objects.equals(i.getName(), configName) ? 1 : 0));

		Set<String> visti = new HashSet<>();
		for (AbstractInstrument inst : ordinati) {
			inst.getFields().removeIf(field -> {
				if (visti.add(field.getFieldName())) {
					return false;
				}
				doppioniRimossi.add(field.getFieldName() + " (" + inst.getName() + ")");
				return true;
			});
		}
	}

	@Override
	protected TabResult handleOutput(InstrumentsProj instruments, TabResult result) throws Exception {
		String action = getSelectedAction();
		String fileName = outputDir + "/" + getOutputFileName() + "_" + dataOggi + ".csv";

		if (action == null || action.equals("Salva File .csv")) {
			return handleCsvOutput(instruments, fileName, result);
		} else if (action.equals("Importa dati con API")) {
			return handleApiOutput(instruments, fileName, result);
		} else {
			result.error = "Errore: valore non riconosciuto per la scelta CSV/API.";
			return result;
		}
	}

	@Override
	protected String getOutputFileName() {
		if (params.isGroupMode()) {
			return "StandardGroupsBundle";
		}
		if (SURVEY_INCLUSION.equals(params.surveyName)) {
			return "InclusionCriteriaBundle";
		}
		if (SURVEY_EXCLUSION.equals(params.surveyName)) {
			return "ExclusionCriteriaBundle";
		}
		return "StandardBundle";
	}

	@Override
	protected String getOperationName() {
		return "STANDARD";
	}

	@Override
	protected String getSelectedAction() {
		return params.combo1;
	}

	@Override
	protected String getToken() {
		// token vuoto/null -> progetto di default letto da config.yml (progetto_default)
		if (params.token == null || params.token.isBlank()) {
			return YamlConfig.getToken(YamlConfig.getProgettoDefault());
		}
		return params.token;
	}

	@Override
	protected String getAdditionalInfo() {
		String gruppi = "";
		if (params.isGroupMode()) {
			gruppi = String.format("""

				GRUPPI SURVEY ELABORATI (estrazione unica dal record sorgente):
				%s
				SURVEY NON PRESENTI NELL'ESTRAZIONE: %s
				""",
				riepilogoGruppi.isEmpty() ? "  (nessuna)\n" : riepilogoGruppi,
				surveyNonTrovate.isEmpty() ? "nessuna" : String.join(", ", surveyNonTrovate));
			gruppi += String.format("""
				VARIABILI ELIMINATE (nome > %d caratteri, instrument configurazione): %s
				""",
				SurveyConfigSnapshot.MAX_FIELD_NAME_LENGTH,
				variabiliTroppoLunghe.isEmpty() ? "nessuna" : String.join(", ", variabiliTroppoLunghe));
		}
		gruppi += String.format("""
				DOPPIONI ELIMINATI (field_name presenti in più instrument): %s
				STRUMENTI NON ACCODATI (field già presenti nel progetto): %s
				""",
				doppioniRimossi.isEmpty() ? "nessuno" : String.join(", ", doppioniRimossi),
				strumentiScartati.isEmpty() ? "nessuno" : String.join(", ", strumentiScartati));
		return String.format("""

				SURVEY_NAME: %s
				RECORD_ID: %s
				SCELTA PROGETTO: %s

				NOTA: se il token non è stato inserito,
				i dati sono stati importati nel progetto di default.
				
				INFO: LISTA ELEMENTI MANTENUTI nel caso di import "user_role".
				      SE non visualizzo nulla allora non ne è stato mantenuto alcuno
				      %s
				%s""", 
				params.surveyName != null ? params.surveyName : "N/A",
				params.recordId,
				params.comboSceltaProgetto,
				String.join("\n      ", listUserRole),
				gruppi
				);
	}
}
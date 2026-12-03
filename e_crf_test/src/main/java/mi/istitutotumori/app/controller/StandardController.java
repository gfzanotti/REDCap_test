package mi.istitutotumori.app.controller;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import mi.istitutotumori.apiredcap.ApiService;
import mi.istitutotumori.app.service.TabResult;
import mi.istitutotumori.e_crf.utils.YamlConfig;

/**
 * Controller unico per il TAB "Standard".
 *
 * A seguito della rifattorizzazione (uniformazione dei TAB Standard/EotEos/QoL)
 * gli Instrument del progetto NON vengono più scelti tramite singole CheckBox,
 * ma letti automaticamente da un record REDCap riferito ad una survey
 * (stesso meccanismo che prima era usato solo dal TAB QoL).
 *
 * Restano invece invariati, con i rispettivi processi/metodi:
 * - il flag "add User Role" (attivo di default)
 * - il flag disattivo "NEW-2"
 * - la scelta del tipo di progetto (crea nuovo progetto / accoda a progetto esistente)
 */
public class StandardController implements ResultReceiver, ConfigReloadable {

	// ATTENZIONE questi attributi devono essere uguali ai valori "fx:id" nei rispettivi file *.fxml
	@FXML private ComboBox<String> combo1Std;
	@FXML private ComboBox<String> comboSceltaProgetto;
	@FXML private TextField tokenStd;
	@FXML private TextField recordStdId;
	@FXML private ComboBox<String> surveyName;
	@FXML private CheckBox userRole;
	@FXML private CheckBox flag8;
	@FXML private CheckBox checkGroupStandard;
	@FXML private CheckBox checkGroupCriteria;
	@FXML private TextArea outputArea;
	
	private Set<String> surveyNonAttive;
	
	public StandardParameters getParameters() {
		String userRoleId = userRole.isSelected() ? userRole.getId() : null;
		return new StandardParameters(
				combo1Std.getValue(),
				tokenStd.getText(),
				recordStdId.getText(),
				surveyName.getValue(),
				comboSceltaProgetto.getValue(),
				userRoleId,
				checkGroupStandard.isSelected(),
				checkGroupCriteria.isSelected());
	}

	public static class StandardParameters {
		public final String combo1, token, recordId, surveyName, comboSceltaProgetto, userRole;
		/** Gruppo "strumento standard + questionari" (survey_strumento_standard, survey_questionnaires). */
		public final boolean groupStandard;
		/** Gruppo "criteri inclusione/esclusione" (survey_inclusion_criteria, survey_exclusion_criteria). */
		public final boolean groupCriteria;

		private StandardParameters(String combo1, String token, String recordId, String surveyName,
				String comboSceltaProgetto, String userRole, boolean groupStandard, boolean groupCriteria) {
			this.combo1 = combo1;
			this.token = token;
			this.recordId = recordId;
			this.surveyName = surveyName;
			this.comboSceltaProgetto = comboSceltaProgetto;
			this.userRole = userRole;
			this.groupStandard = groupStandard;
			this.groupCriteria = groupCriteria;
		}

		/** @return true se è attiva la gestione centralizzata (uno dei due gruppi selezionato) */
		public boolean isGroupMode() {
			return groupStandard || groupCriteria;
		}

		@Override public String toString() {
			return "combo1=" + combo1 + ", token=" + token + ", recordId=" + recordId
					+ ", surveyName=" + surveyName + ", comboSceltaProgetto=" + comboSceltaProgetto
					+ ", groupStandard=" + groupStandard + ", groupCriteria=" + groupCriteria;
		}
	}

	@FXML
	private void initialize() {

		combo1Std.getItems().addAll("Salva File .csv", "Importa dati con API");
		comboSceltaProgetto.getItems().addAll("crea nuovo progetto", "accoda a progetto esistente");
		
		// Survey non attive (YAML) e popolamento della ComboBox "surveyName" (API REDCap)
		caricaSurveyDaConfig();

		// QUESTO COMPORTAMENTO POSSO GESTIRLO ANCHE NEL FILE FXML 
		// "add User Role" attivo di default (comportamento invariato dal 25.04.2026)
		//userRole.setSelected(true);
		//userRole.setDisable(false);

		// flag "NEW-2" resta disattivo
		flag8.setDisable(true);

		// Con un gruppo di survey attivo la scelta della singola survey non è più usata
		surveyName.disableProperty().bind(
				checkGroupStandard.selectedProperty().or(checkGroupCriteria.selectedProperty()));
	}

	/** Usato dal pulsante "Refresh": rilegge config.yml e ricarica le survey. */
	@Override
	public void reloadConfig() {
		caricaSurveyDaConfig();
	}

	/**
	 * Legge le survey non attive dal file YAML e popola la ComboBox "surveyName"
	 * con le survey attive ottenute tramite API REDCap, mantenendo la selezione se possibile.
	 */
	private void caricaSurveyDaConfig() {
		String selezionata = surveyName.getValue();

		surveyNonAttive = YamlConfig.getSurveyNonAttive();
		surveyName.getItems().clear();

		try {
			// leggo le survey attive tramite API REDCap e le filtro con quelle non attive lette dal file YAML
			List<String> surveyApiInstrumentNames = ApiService.getSurveyInstrumentNames();

			List<String> surveyAttive = surveyApiInstrumentNames.stream()
					.filter(survey -> !surveyNonAttive.contains(survey))
					.collect(Collectors.toList());

			surveyName.getItems().addAll(surveyAttive);
		} catch (Exception e) {
			e.printStackTrace();
		}

		if (selezionata != null && surveyName.getItems().contains(selezionata)) {
			surveyName.setValue(selezionata);
		} else if (!surveyName.getItems().isEmpty()) {
			surveyName.getSelectionModel().selectFirst();
		}
	}

	@Override
    public void showResult(TabResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append(result.error != null ? result.error : result.message);

        if (result.removedVars != null && !result.removedVars.isEmpty()) {
            sb.append("*** VARIABILI CHE CAUSANO RIMOZIONE DELLE BRANCHING LOGIC (removedVars) ***\n");
            result.removedVars.forEach((instrumentName, vars) -> {
                if (vars != null && !vars.isEmpty()) {
                    sb.append(String.format("- %s: %s%n", instrumentName, vars));
                }
            });
        }

        outputArea.setText(sb.toString());
    }

}


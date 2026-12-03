package mi.istitutotumori.app.service;

import java.util.Map;
import java.util.Set;

public class TabResult {
	public String message;   // messaggio informativo finale
	public String error;     // eventuale errore

	// Report prodotto da BranchingLogicValidator.validateProject(): per ogni
	// Instrument, il set delle variabili rimosse dalla branching_logic perché
	// non presenti nel progetto. Popolato in BaseRunnerService.execute().
	public Map<String, Set<String>> removedVars;

	public boolean hasError() {
		return error != null && !error.isEmpty();
	}
}

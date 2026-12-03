package mi.istitutotumori.e_crf;

import java.util.List;

/**
 * Interfaccia comune a tutti gli "Strumenti" (Instrument, cioè i singoli "form"
 * di un progetto REDCap), ciascuno composto da un nome e da una lista di {@link Field}.
 * <p>
 * Sfrutta i metodi {@code default} di Java 8+ per fornire, a partire dai soli
 * metodi astratti {@link #getName()} e {@link #getFields()}, operazioni di
 * convenienza condivise da tutte le implementazioni (aggiunta/ricerca di campi,
 * estrazione dell'elenco dei nomi di variabile).
 *
 * @author Gianfranco Zanotti
 */
public interface AbstractInstrument {

	/** @return il nome dell'Instrument (corrisponde al "Form Name" di REDCap). */
	String getName();

	/** @return la lista (mutabile) dei {@link Field} che compongono l'Instrument. */
    List<Field> getFields();

    /**
     * Aggiunge un singolo {@link Field} alla lista dei campi dell'Instrument.
     * @param f il campo da aggiungere
     */
    default void addField(Field f) {
        getFields().add(f);
    }

    /**
     * Aggiunge più {@link Field} alla lista dei campi dell'Instrument.
     * @param fs la lista di campi da aggiungere
     */
    default void addListField(List<Field> fs) {
        getFields().addAll(fs);
    }

    /**
     * Cerca un campo per nome.
     * @param fieldName il nome del campo (variabile) da cercare
     * @return il {@link Field} corrispondente, oppure {@code null} se non trovato
     */
    default Field getField(String fieldName) {
        return getFields().stream()
                .filter(f -> f.getFieldName().equals(fieldName))
                .findFirst()
                .orElse(null);
    }
    

    /** @return la lista dei nomi (variable_name) di tutti i campi dell'Instrument. */
    default List<String> getVariableNameSet() {
        return getFields().stream()
                .map(Field::getFieldName)
                .toList();
    }
    
    /**
     * Valida la branching_logic di tutti i field dell'instrument rispetto alle variabili disponibili.
     * Se la branching_logic contiene variabili non disponibili, viene spostata nel field_annotation.
     * @param availableVariables lista di nomi di variabili disponibili nel progetto
     */
    /*
    default void validateAllBranchingLogic(List<String> availableVariables) {
        if (availableVariables == null || availableVariables.isEmpty()) {
            return;
        }
        
        List<Field> fields = getFields();
        for (int i = 0; i < fields.size(); i++) {
            Field original = fields.get(i);
            Field validated = original.validateBranchingLogic(availableVariables);
            
            // Se il field è stato modificato, sostituiscilo nella lista
            if (validated != original) {
                fields.set(i, validated);
            }
        }
    }
    */
}
// end class
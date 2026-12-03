package mi.istitutotumori.e_crf;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link AbstractInstrument} per l'instrument di configurazione delle survey ("configuration survey").
 * <p>
 * Costruito dinamicamente a partire dai nomi delle variabili estratte dal record sorgente
 * (Variable / Field Name). Ogni campo viene creato con {@code field_type = text}.
 */
public class ConfigurationSurveyInstrument implements AbstractInstrument {

	/** Tipo REDCap usato per tutti i campi di configurazione. */
	static final String FIELD_TYPE = "text";

	private final String name;
	private final List<Field> fields = new ArrayList<>();

	/**
	 * @param name       nome dell'instrument (Form Name)
	 * @param fieldNames nomi delle variabili estratte dal record sorgente
	 */
	ConfigurationSurveyInstrument(String name, List<String> fieldNames) {
		this.name = name;
		for (String fieldName : fieldNames) {
			fields.add(new Field.FieldBuilder()
					.fieldName(fieldName)
					.formName(this.name)
					.fieldType(FIELD_TYPE)
					.build());
		}
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public List<Field> getFields() {
		return this.fields;
	}

	@Override
	public String toString() {
		return "Instrument :   ***  %s  ***;%n %s".formatted(getName(), fields);
	}
} // end class

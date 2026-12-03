package mi.istitutotumori.e_crf;

import java.util.ArrayList;
import java.util.List;

import mi.istitutotumori.tracing.ExcludeTrace;

/**
 * {@link AbstractInstrument} speciale, inserito automaticamente all'inizio di
 * ogni progetto REDCap, che rappresenta il "Form 1" contenente il solo campo
 * "Record ID" (l'identificativo di record richiesto da REDCap come primo campo
 * del primo instrument).
 * <p>
 * Implementata come singleton (vedi {@link #getInit()}) perché il suo contenuto
 * non dipende da alcun parametro esterno ed è identico per tutti i progetti.
 * Utilizzata in fase di costruzione del progetto da
 * {@code LabRunnerService}, {@code StandardRunnerService},
 * {@code RunnerServiceUtils} e {@code RunnerServiceHelper}.
 *
 * @author Gianfranco Zanotti
 * @since 0.1.7
 */
public class InitInstrument implements AbstractInstrument {

	private static InitInstrument instance;
	private final List<Field> fields = new ArrayList<>();
	private String name = "Record ID";

	private InitInstrument() {
		fields.add(Field.fromConstData("0", "form_1"));

	}
	
	/**
	 * Restituisce l'unica istanza (singleton, creata al primo utilizzo) di {@code InitInstrument}.
	 * @return l'istanza condivisa di {@code InitInstrument}
	 */
	@ExcludeTrace(reason = "NON utile")
	public static InitInstrument getInit() {
		if (instance == null) {
			instance = new InitInstrument();
		}
		return instance;
	}

	@Override
	public String getName() {
		return this.name;
	}

	@Override
	public List<Field> getFields() {
		return this.fields;
	}
	
	@Override
	public String toString() {
	    return "InitInstrument{" +
	            "name='" + name + '\'' +
	            ", fields=" + fields +
	            '}';
	}
}

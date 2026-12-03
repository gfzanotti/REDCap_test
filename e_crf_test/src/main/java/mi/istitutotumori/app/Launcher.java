package mi.istitutotumori.app;

/**
 * Entry-point "non-JavaFX" del jar eseguibile.
 * <p>
 * Quando un fat-jar/uber-jar non modulare viene lanciato con {@code java -jar}, se la classe
 * indicata come {@code Main-Class} nel manifest estende direttamente
 * {@link javafx.application.Application}, il launcher nativo della JVM esegue un controllo
 * speciale e, non trovando il modulo {@code javafx.graphics} sul <em>module-path</em> (perché
 * qui JavaFX è incluso come semplici jar sul classpath), si rifiuta di avviare l'applicazione
 * stampando:
 * <pre>Error: JavaFX runtime components are missing, and are required to run this application</pre>
 * anche se le classi JavaFX sono effettivamente presenti ed utilizzabili.
 * <p>
 * La soluzione ufficiale (documentata da OpenJFX) è usare come {@code Main-Class} una classe
 * "ponte" che NON estende {@link javafx.application.Application}, e che si limita a invocare il
 * vero entry-point dell'applicazione JavaFX ({@link MainApp#main(String[])}). Questa classe
 * assolve esattamente questo compito.
 *
 * @author Gianfranco Zanotti
 */
public final class Launcher {

	private Launcher() {
		// Utility class: nessuna istanza.
	}

	public static void main(String[] args) {
		MainApp.main(args);
	}
}

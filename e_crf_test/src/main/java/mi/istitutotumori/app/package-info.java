/**
 * Punto di ingresso dell'applicazione desktop JavaFX <b>e_crf</b>.
 * <p>
 * Contiene la classe {@link mi.istitutotumori.app.MainApp}, che avvia lo stage
 * principale e carica la scena radice (FXML), e la classe di supporto
 * {@link mi.istitutotumori.app.VersionUtil} per la lettura della versione
 * dell'applicazione (es. da {@code pom.xml}/manifest).
 * <p>
 * I package figli {@link mi.istitutotumori.app.controller} e
 * {@link mi.istitutotumori.app.service} contengono rispettivamente i controller
 * JavaFX (MVC) e i servizi applicativi (business logic, chiamate asincrone).
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.app;

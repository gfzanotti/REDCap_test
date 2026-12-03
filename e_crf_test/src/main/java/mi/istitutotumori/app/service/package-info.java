/**
 * Servizi applicativi (livello di business logic) dell'applicazione e_crf.
 * <p>
 * Le classi di questo package orchestrano la costruzione degli
 * {@link mi.istitutotumori.e_crf.InstrumentsProj}, la validazione della
 * branching logic e l'invio/esportazione dei dati, disaccoppiando i
 * {@link mi.istitutotumori.app.controller controller} JavaFX dalla logica di dominio.
 * <ul>
 *   <li>{@link mi.istitutotumori.app.service.RunnerService} - interfaccia comune ai servizi "runner";</li>
 *   <li>{@link mi.istitutotumori.app.service.BaseRunnerService} - implementazione base con le operazioni
 *       condivise (costruzione progetto, validazione, invio);</li>
 *   <li>{@link mi.istitutotumori.app.service.StandardRunnerService} e
 *       {@link mi.istitutotumori.app.service.LabRunnerService} - specializzazioni per i progetti
 *       "standard" e "laboratorio";</li>
 *   <li>{@link mi.istitutotumori.app.service.RunnerServiceUtils} e
 *       {@link mi.istitutotumori.app.service.RunnerServiceHelper} - metodi di supporto condivisi;</li>
 *   <li>{@link mi.istitutotumori.app.service.TabResult} - esito elaborazione da riportare alla UI.</li>
 * </ul>
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.app.service;

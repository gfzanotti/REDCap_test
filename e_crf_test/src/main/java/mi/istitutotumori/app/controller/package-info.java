/**
 * Controller JavaFX (livello "C" del pattern MVC) dell'applicazione e_crf.
 * <p>
 * Ogni controller è associato ad una vista FXML e coordina l'interazione tra
 * l'interfaccia utente e i servizi applicativi del package
 * {@link mi.istitutotumori.app.service}. Le classi principali sono:
 * <ul>
 *   <li>{@link mi.istitutotumori.app.controller.RootController} - controller della finestra principale
 *       e dei tab condivisi (es. tab di aiuto/documentazione);</li>
 *   <li>{@link mi.istitutotumori.app.controller.StandardController} e
 *       {@link mi.istitutotumori.app.controller.LabController} - controller specifici per i progetti
 *       "standard" e "laboratorio";</li>
 *   <li>{@link mi.istitutotumori.app.controller.RunnerDispatcher} - instrada le richieste utente
 *       verso il servizio applicativo corretto;</li>
 *   <li>{@link mi.istitutotumori.app.controller.DialogService} e
 *       {@link mi.istitutotumori.app.controller.ProgressDialogFactory} - utility per dialoghi
 *       modali e finestre di avanzamento;</li>
 *   <li>{@link mi.istitutotumori.app.controller.ControllerUtilsMethod} - metodi statici di supporto
 *       (es. generazione/visualizzazione della documentazione Javadoc in-app);</li>
 *   <li>{@link mi.istitutotumori.app.controller.ResultReceiver} - callback per la ricezione asincrona
 *       dei risultati di elaborazione.</li>
 * </ul>
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.app.controller;

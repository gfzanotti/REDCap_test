/**
 * Contratto di "sanitizzazione" applicato ai valori dei campi ({@code Field})
 * prima del loro utilizzo (export CSV/JSON, invio tramite API REDCap).
 * <p>
 * L'unica astrazione del package, {@link mi.istitutotumori.e_crf.sanitize.SanitizerApi},
 * definisce le operazioni che una classe deve implementare per ripulire/normalizzare
 * i propri dati testuali (es. rimozione di caratteri di controllo, normalizzazione
 * degli spazi, escaping per CSV/JSON).
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.e_crf.sanitize;

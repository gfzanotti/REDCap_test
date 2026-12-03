/**
 * Client per le API REST di REDCap, costruito seguendo la documentazione
 * ufficiale e l'ambiente "API Playground" di REDCap.
 * <p>
 * {@link mi.istitutotumori.apiredcap.AbstractApiRedcap} è la classe astratta base
 * che gestisce i parametri comuni a tutte le chiamate (token, content, action, format, ...)
 * e l'esecuzione della richiesta HTTP POST ({@code doPost()}). Le sottoclassi specializzano
 * la chiamata per un determinato "content" dell'API REDCap:
 * <ul>
 *   <li>{@link mi.istitutotumori.apiredcap.ApiMetaData} - esportazione/importazione del data dictionary
 *       ({@code content=metadata});</li>
 *   <li>{@link mi.istitutotumori.apiredcap.ApiRecord} - esportazione dei record ({@code content=record});</li>
 *   <li>{@link mi.istitutotumori.apiredcap.ApiUserRights} - gestione dei diritti utente
 *       ({@code content=user}, varianti su {@code content});</li>
 *   <li>{@link mi.istitutotumori.apiredcap.ApiService} - facciata di alto livello usata dai servizi
 *       applicativi per orchestrare le chiamate API necessarie ad un caso d'uso.</li>
 * </ul>
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.apiredcap;

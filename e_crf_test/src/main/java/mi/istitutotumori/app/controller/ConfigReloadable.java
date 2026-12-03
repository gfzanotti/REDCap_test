package mi.istitutotumori.app.controller;

/**
 * Implementata dai controller dei TAB che mantengono in memoria valori letti da config.yml,
 * così il pulsante "Refresh" può ricaricarli senza riavviare l'applicazione.
 */
public interface ConfigReloadable {

    /** Rilegge il file di configurazione e aggiorna i valori della tab. */
    void reloadConfig();
}

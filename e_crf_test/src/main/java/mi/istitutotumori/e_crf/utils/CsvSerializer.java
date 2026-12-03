package mi.istitutotumori.e_crf.utils;

import java.util.List;

import mi.istitutotumori.tracing.ExcludeTrace;

/**
 * Serializzatore CSV minimale: converte una tabella (lista di righe, ciascuna
 * lista di celle testuali) in una stringa CSV, applicando il quoting/escaping
 * RFC 4180 (doppio apice raddoppiato) a ciascuna cella.
 * <p>
 * Escluso dal tracciamento automatico ({@link ExcludeTrace}) perché invocato
 * molto frequentemente e privo di interesse diagnostico.
 *
 * @author Gianfranco Zanotti
 */
@ExcludeTrace(reason = "NON utile")	
public class CsvSerializer {

    /**
     * Serializza l'intera tabella in formato CSV (una riga di output per riga di input,
     * terminata da {@code \n}).
     * @param table la tabella da serializzare, come lista di righe (lista di celle)
     * @return la rappresentazione CSV della tabella
     */
    public String serialize(List<List<String>> table) {
        StringBuilder sb = new StringBuilder();

        for (List<String> row : table) {
            sb.append(serializeRow(row)).append("\n");
        }

        return sb.toString();
    }

    /**
     * Serializza una singola riga, effettuando l'escaping di ogni cella e
     * unendo i valori con la virgola come separatore.
     * @param row la riga (lista di celle) da serializzare
     * @return la riga CSV risultante
     */
    private String serializeRow(List<String> row) {
        return row.stream()
                  .map(this::escape)
                  //.reduce((a, b) -> a + ";" + b)   // determina il separatore
                  //.reduce((a, b) -> a + "\t" + b)   // determina il separatore
                  .reduce((a, b) -> a + "," + b)   // determina il separatore
                  .orElse("");
    }

    /**
     * Applica il quoting CSV (RFC 4180) ad un singolo valore: racchiude il
     * valore tra doppi apici e raddoppia ogni doppio apice interno.
     * @param value il valore da sottoporre ad escaping (può essere {@code null})
     * @return il valore tra doppi apici, pronto per l'inserimento in una riga CSV
     */
    private String escape(String value) {
        if (value == null) return "\"\"";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}

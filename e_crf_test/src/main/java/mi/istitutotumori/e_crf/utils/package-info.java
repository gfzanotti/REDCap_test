/**
 * Classi di utilità per la validazione e la serializzazione degli Instrument/Field
 * del modello {@link mi.istitutotumori.e_crf}.
 * <p>
 * Il package raggruppa due famiglie di funzionalità:
 * <ul>
 *   <li><b>Validazione della branching logic</b>: {@link mi.istitutotumori.e_crf.utils.BranchingLogicValidator}
 *       verifica l'esistenza delle variabili referenziate nella {@code branching_logic} rispetto all'insieme
 *       di variabili disponibili nel progetto, mentre
 *       {@link mi.istitutotumori.e_crf.utils.BranchingLogicSyntaxValidator} ne verifica la correttezza
 *       grammaticale (parentesi, operatori, funzioni note, ecc.);</li>
 *   <li><b>Serializzazione</b>: {@link mi.istitutotumori.e_crf.utils.CsvWriter},
 *       {@link mi.istitutotumori.e_crf.utils.CsvSerializer}, {@link mi.istitutotumori.e_crf.utils.JsonUtils},
 *       {@link mi.istitutotumori.e_crf.utils.InstrumentCsvBuilder},
 *       {@link mi.istitutotumori.e_crf.utils.SerializeInst2CsvString} e
 *       {@link mi.istitutotumori.e_crf.utils.SerializeInst2JsonString} convertono gli Instrument in formato
 *       CSV o JSON pronto per l'importazione/esportazione tramite le API REDCap.</li>
 * </ul>
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.e_crf.utils;

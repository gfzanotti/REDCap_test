/**
 * Modello di dominio dell'applicazione e_crf.
 * <p>
 * Contiene le astrazioni e le implementazioni concrete degli <b>Instrument</b>
 * (i singoli "form" di un progetto REDCap) e dei relativi <b>Field</b>, oltre
 * all'oggetto {@link mi.istitutotumori.e_crf.InstrumentsProj} che rappresenta
 * l'intero progetto REDCap (insieme di Instrument).
 * <p>
 * Le classi principali del package sono:
 * <ul>
 *   <li>{@link mi.istitutotumori.e_crf.AbstractInstrument} - interfaccia comune a tutti gli Instrument;</li>
 *   <li>{@link mi.istitutotumori.e_crf.Field} - rappresenta un singolo campo (variabile) di un Instrument;</li>
 *   <li>{@link mi.istitutotumori.e_crf.StandardInstrument}, {@link mi.istitutotumori.e_crf.LabInstrument},
 *       {@link mi.istitutotumori.e_crf.ConfLabDataInstrument}, {@link mi.istitutotumori.e_crf.InitInstrument}
 *       - implementazioni concrete di Instrument per i diversi casi d'uso;</li>
 *   <li>{@link mi.istitutotumori.e_crf.InstrumentFactory} - factory per la creazione degli Instrument
 *       in base ad un tipo testuale;</li>
 *   <li>{@link mi.istitutotumori.e_crf.InstrumentsProj} e {@link mi.istitutotumori.e_crf.InstrumentsProjBuilder}
 *       - rappresentano, rispettivamente, il progetto REDCap completo e il builder fluente per costruirlo.</li>
 * </ul>
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.e_crf;

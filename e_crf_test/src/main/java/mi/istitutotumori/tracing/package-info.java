/**
 * Infrastruttura di tracciamento (logging) trasversale basata su AspectJ.
 * <p>
 * {@link mi.istitutotumori.tracing.TraceAspect} è un aspetto che intercetta
 * l'esecuzione dei metodi dell'applicazione per registrarne ingresso/uscita
 * (e relativi parametri/esito) nel log applicativo, senza richiedere codice
 * di logging esplicito all'interno dei singoli metodi. L'annotazione
 * {@link mi.istitutotumori.tracing.ExcludeTrace} permette di escludere
 * selettivamente metodi o classi dal tracciamento automatico (es. metodi
 * invocati molto frequentemente o privi di interesse diagnostico).
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package mi.istitutotumori.tracing;

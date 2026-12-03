/**
 * Strumenti di sviluppo (non distribuiti in produzione) per la generazione
 * automatica di diagrammi UML/PlantUML e call-graph a partire dal codice
 * sorgente del progetto, tramite la libreria <i>JavaParser</i>.
 * <p>
 * <b>Nota di manutenzione</b>: le classi {@link utility_uml.Uml},
 * {@link utility_uml.Uml_0}, {@link utility_uml.Uml_1} e {@link utility_uml.Uml_2}
 * rappresentano versioni evolutive dello stesso generatore di diagrammi delle classi
 * (ognuna aggiunge funzionalità rispetto alla precedente: risoluzione dei tipi,
 * esclusione package, raggruppamento per package, ecc.). Sono mantenute a scopo
 * storico/di confronto; per nuovi sviluppi si raccomanda di usare/estendere solo
 * la versione più recente ({@link utility_uml.Uml_2}) e di rimuovere le altre
 * non appena non sono più necessarie, per evitare duplicazione di codice.
 * {@link utility_uml.CallGraphPuml} genera invece un call-graph (chi chiama chi)
 * in formato PlantUML.
 * <p>
 * Queste classi espongono un metodo {@code main} e vengono eseguite manualmente
 * durante lo sviluppo; non sono parte dell'applicazione runtime e_crf.
 *
 * @author Gianfranco Zanotti
 * @since 1.0
 */
package utility_uml;

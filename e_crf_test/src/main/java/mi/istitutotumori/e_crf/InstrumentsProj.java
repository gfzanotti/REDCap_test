package mi.istitutotumori.e_crf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import mi.istitutotumori.e_crf.utils.BranchingLogicValidator;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Rappresenta un intero progetto REDCap, composto da più {@link AbstractInstrument}.
 * <p>
 * Il costruttore è package-private: l'istanza va costruita obbligatoriamente
 * tramite {@link InstrumentsProjBuilder}.
 *
 * @author Gianfranco Zanotti
 */
public class InstrumentsProj {

    private final List<AbstractInstrument> instruments;

    /** Costruttore package-private: uso obbligatorio del {@link InstrumentsProjBuilder}. */
    InstrumentsProj() {
        this.instruments = new ArrayList<>();
    }

    // Factory per ottenere il builder
//    public static InstrumentsProjBuilder builder() {
//        return new InstrumentsProjBuilder();
//    }

    /**
     * Aggiunge uno strumento al progetto.
     * @param inst l'{@link AbstractInstrument} da aggiungere
     */
    void addInstrument(AbstractInstrument inst) {
        instruments.add(inst);
    }
    
    /**
     * Rimuove dal progetto il primo {@link AbstractInstrument} con il nome indicato.
     * @param name il nome (Form Name) dell'instrument da rimuovere
     * @return {@code true} se un instrument è stato rimosso
     */
    public boolean removeInstrumentByName(String name) {
        return instruments.removeIf(i -> i.getName().equals(name));
    }

    /** @return una vista immutabile della lista degli {@link AbstractInstrument} del progetto. */
    public List<AbstractInstrument> getInstruments() {
        return Collections.unmodifiableList(instruments);
    }
    
    /** @return la lista dei nomi (Form Name) di tutti gli instruments del progetto. */
    public List<String> getListNameInstruments() {
        return instruments.stream().map(i -> i.getName()).toList();
    }
    

    /** Rimuove tutti gli instruments dal progetto. */
    void reset() {
        instruments.clear();
    }
    
    /**
     * Valida la branching_logic di tutti i field di tutti gli instruments del progetto.
     * Se la branching_logic contiene variabili non disponibili nel progetto, 
     * viene spostata nel field_annotation.
     * 
     * Questo metodo dovrebbe essere chiamato dopo che tutti gli instruments sono stati aggiunti al progetto.
     *
     * @return una mappa {@code nome instrument -> insieme di variabili rimosse}, per i soli
     *         instruments in cui sono state rilevate e rimosse variabili non valide
     */
    public Map<String, Set<String>> validateAllBranchingLogic() {
        Logger log = LogManager.getLogger("bl_Logger");
        BranchingLogicValidator validator = new BranchingLogicValidator();
        Map<String, Set<String>> report = validator.validateProject(this.instruments, true);
        if (report != null && !report.isEmpty()) {
            // Log summary using bl_Logger
            report.forEach((inst, vars) -> {
                if (vars != null && !vars.isEmpty()) {
                    log.info("[BranchingLogicValidator] Instrument={} removedVars={}", inst, vars);
                }
            });
        }
        return report;
    }

    @Override
    public String toString() {
        return instruments.stream()
                .map(AbstractInstrument::toString)
                .collect(Collectors.joining("\n"));
    }
}

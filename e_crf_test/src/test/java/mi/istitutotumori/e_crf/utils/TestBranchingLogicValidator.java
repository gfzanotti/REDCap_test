package mi.istitutotumori.e_crf.utils;

//import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import mi.istitutotumori.e_crf.AbstractInstrument;

public class TestBranchingLogicValidator {
    @Test
    public void testValidateProject() {
        BranchingLogicValidator validator = new BranchingLogicValidator();
        List<AbstractInstrument> instruments = new ArrayList<>();
        
        validator.toString();
        instruments.toString();
        
        // Aggiungi qui i test per il metodo validateProject
        // Ad esempio:
        // Map<String, Set<String>> result = validator.validateProject(instruments);
        // assertNotNull(result);
    }
}
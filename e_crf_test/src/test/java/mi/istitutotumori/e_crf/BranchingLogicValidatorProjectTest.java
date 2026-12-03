package mi.istitutotumori.e_crf;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import mi.istitutotumori.e_crf.utils.BranchingLogicValidator;

/**
 * Test di integrazione per {@link BranchingLogicValidator#validateProject(List)}:
 * verifica che, a livello di intero progetto, la branching_logic bloccante
 * (variabile non esistente) venga spostata nel field_annotation e riportata
 * nel report restituito.
 */
@DisplayName("BranchingLogicValidator: validazione a livello di progetto")
class BranchingLogicValidatorProjectTest {

    private static Field.FieldBuilder aField(String fieldName, String label) {
        return new Field.FieldBuilder().fieldName(fieldName).formName("f").fieldType("text").fieldLabel(label);
    }

    @Test
    @DisplayName("una branching logic con variabile inesistente viene spostata in annotation e segnalata nel report")
    void validateProject_movesBlockingBranchingLogicToAnnotationAndReportsIt() {
        StandardInstrument inst = new StandardInstrument();

        // Field esistente (farà parte delle variabili disponibili)
        Field existingVarField = aField("exist_var", "lbl").build();
        inst.addField(existingVarField);

        // Field con branching logic che referenzia una variabile inesistente 'missing_var'
        String blockingLogic = "[missing_var] = '1'";
        Field fieldWithBlockingLogic = aField("f_with_bl", "lbl2").branchingLogic(blockingLogic).build();
        inst.addField(fieldWithBlockingLogic);

        BranchingLogicValidator validator = new BranchingLogicValidator();
        Map<String, Set<String>> report = validator.validateProject(List.of(inst));

        // Dopo la validazione il field deve avere branchingLogic vuota e l'annotation
        // deve contenere la logica originale
        Field updated = inst.getField("f_with_bl");
        assertNotNull(updated);
        assertTrue(updated.getBranchingLogic() == null || updated.getBranchingLogic().isBlank(),
                "branchingLogic dovrebbe essere vuota dopo la validazione");
        assertNotNull(updated.getFieldAnnotation());
        assertTrue(updated.getFieldAnnotation().contains("missing_var"),
                "l'annotation deve contenere la logica originale");

        // Il report deve contenere lo strumento e la variabile rimossa
        assertNotNull(report);
        assertTrue(report.containsKey(inst.getName()));
        assertTrue(report.get(inst.getName()).contains("missing_var"));
    }
}

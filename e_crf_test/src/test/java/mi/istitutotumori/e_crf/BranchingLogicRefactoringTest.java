package mi.istitutotumori.e_crf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Test per verificare che la branching_logic venga correttamente spostata
 * nel field_annotation quando contiene variabili non disponibili nel progetto
 * (validazione basata sull'ESISTENZA delle variabili, vedi {@link mi.istitutotumori.e_crf.utils.BranchingLogicValidator}).
 * <p>
 * Per la validazione della SINTASSI grammaticale di una branching_logic
 * (parentesi, operatori and/or/not, operatori di confronto, funzioni come
 * datediff, ecc.) vedere invece
 * {@code mi.istitutotumori.e_crf.utils.BranchingLogicSyntaxValidatorTest}.
 */
@DisplayName("BranchingLogicValidator: validazione basata su esistenza delle variabili")
class BranchingLogicRefactoringTest {

    // ------------------------------------------------------------------
    // Helper di costruzione, per ridurre la duplicazione tra i vari test
    // ------------------------------------------------------------------

    private static Field.FieldBuilder aField(String fieldName) {
        return new Field.FieldBuilder()
                .fieldName(fieldName)
                .formName("test_form")
                .fieldType("text");
    }

    // ==================================================================
    // Validazione a livello di singolo Field
    // ==================================================================
    @Nested
    @DisplayName("Validazione di un singolo Field")
    class SingleFieldValidation {

        @Test
        @DisplayName("branching logic con variabili tutte disponibili resta invariata")
        void branchingLogicWithAvailableVariablesRemainsUnchanged() {
            Field field = aField("test_field")
                    .branchingLogic("[lab_test] = '1' and [record_id] = '123'")
                    .build();

            List<String> availableVars = List.of("record_id", "lab_test", "hlt_date");

            Field validatedField = field.validateBranchingLogic(availableVars);

            assertEquals("[lab_test] = '1' and [record_id] = '123'", validatedField.getBranchingLogic());
            assertEquals("", validatedField.getFieldAnnotation());
        }

        @Test
        @DisplayName("branching logic con variabili mancanti viene spostata in field_annotation")
        void branchingLogicWithMissingVariablesIsMovedToAnnotation() {
            Field field = aField("test_field")
                    .branchingLogic("[missing_var1] = '1' and [record_id] = '123'")
                    .build();

            // missing_var1 NON è disponibile nel progetto
            List<String> availableVars = List.of("record_id", "lab_test", "hlt_date");

            Field validatedField = field.validateBranchingLogic(availableVars);

            assertEquals("", validatedField.getBranchingLogic());
            assertTrue(validatedField.getFieldAnnotation().contains("[missing_var1] = '1' and [record_id] = '123'"));
        }

        @Test
        @DisplayName("branching logic non valida viene mergiata con un'annotation preesistente")
        void branchingLogicWithMissingVariablesMergesWithExistingAnnotation() {
            Field field = aField("test_field")
                    .branchingLogic("[missing_var1] = '1'")
                    .fieldAnnotation("Existing annotation")
                    .build();

            List<String> availableVars = List.of("record_id", "lab_test");

            Field validatedField = field.validateBranchingLogic(availableVars);

            assertEquals("", validatedField.getBranchingLogic());
            assertTrue(validatedField.getFieldAnnotation().contains("Existing annotation"));
            assertTrue(validatedField.getFieldAnnotation().contains("[missing_var1] = '1'"));
            assertTrue(validatedField.getFieldAnnotation().contains("&"));
        }

        @Test
        @DisplayName("[event-name] è una variabile speciale non bloccante")
        void eventNameVariableIsNeverBlocking() {
            Field field = aField("test_field")
                    .branchingLogic("[event-name] = 'c1_arm_1' and [lab_test] = '1'")
                    .build();

            // event-name NON è nella lista, ma non deve bloccare la validazione
            List<String> availableVars = List.of("record_id", "lab_test", "hlt_date");

            Field validatedField = field.validateBranchingLogic(availableVars);

            assertEquals("[event-name] = 'c1_arm_1' and [lab_test] = '1'", validatedField.getBranchingLogic());
            assertEquals("", validatedField.getFieldAnnotation());
        }
    }

    // ==================================================================
    // Validazione a livello di intero progetto
    // ==================================================================
    @Nested
    @DisplayName("Validazione a livello di progetto (InstrumentsProj)")
    class ProjectLevelValidation {

        @Test
        @DisplayName("il progetto sposta selettivamente solo le branching logic bloccanti")
        void projectValidationMovesOnlyBlockingBranchingLogic() {
            InstrumentsProjBuilder projBuilder = new InstrumentsProjBuilder();
            StandardInstrument inst = new StandardInstrument("test_instrument");

            Field field1 = aField("record_id").build();

            Field field2 = aField("lab_test")
                    .fieldType("yesno")
                    .branchingLogic("[record_id] = '1'")  // valido: record_id esiste
                    .build();

            Field field3 = aField("alert_field")
                    .fieldType("descriptive")
                    .branchingLogic("[missing_field] = '1'")  // non valido: missing_field non esiste
                    .build();

            inst.addField(field1);
            inst.addField(field2);
            inst.addField(field3);
            projBuilder.addInstrument(inst);

            // build() NON valida più automaticamente: la validazione è centralizzata
            // e va eseguita esplicitamente UNA SOLA VOLTA sul progetto completo,
            // subito prima dell'invio (vedi BaseRunnerService).
            InstrumentsProj project = projBuilder.build();
            project.validateAllBranchingLogic();

            List<Field> fields = project.getInstruments().get(0).getFields();

            assertEquals("[record_id] = '1'", fields.get(1).getBranchingLogic(),
                    "field2 dovrebbe mantenere la branching_logic valida");

            assertEquals("", fields.get(2).getBranchingLogic(),
                    "field3 dovrebbe avere branching_logic vuota dopo lo spostamento");
            assertTrue(fields.get(2).getFieldAnnotation().contains("[missing_field] = '1'"),
                    "field3 dovrebbe riportare la logica originale nel field_annotation");
        }
    }
}

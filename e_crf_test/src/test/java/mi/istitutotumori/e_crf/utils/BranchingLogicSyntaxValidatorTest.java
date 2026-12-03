package mi.istitutotumori.e_crf.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import mi.istitutotumori.e_crf.utils.BranchingLogicSyntaxValidator.SyntaxResult;

/**
 * Test della SINTASSI (grammatica) delle espressioni {@code branching_logic}.
 * <p>
 * A differenza di {@code BranchingLogicRefactoringTest}/{@code BranchingLogicValidatorProjectTest}
 * (che verificano solo l'esistenza delle variabili nel progetto), qui si valida la
 * correttezza formale dell'espressione: parentesi bilanciate, operatori logici
 * ({@code and}/{@code or}/{@code not}), operatori di confronto, riferimenti a
 * campo/evento validi e chiamate a funzione (es. {@code datediff}).
 */
class BranchingLogicSyntaxValidatorTest {

    // Liste "di dominio" comuni usate nei vari test, in stile REDCap reale.
    private static final List<String> FIELD_NAMES = List.of(
            "hlt_date", "chemotherapy", "lab_test", "record_id"
    );

    private static final List<String> EVENT_NAMES = List.of(
            "c1_arm_1", "c4_arm_1", "c7_arm_1", "c10_arm_1",
            "c1_acp__fla_arm_1", "c2_acp__fla_arm_1", "c3_acp__fla_arm_1", "c4_acp__fla_arm_1"
    );

    private BranchingLogicSyntaxValidator validator() {
        return new BranchingLogicSyntaxValidator(FIELD_NAMES, EVENT_NAMES);
    }

    // ==================================================================
    // CASI VALIDI
    // ==================================================================
    @Nested
    @DisplayName("Espressioni sintatticamente valide")
    class ValidCases {

        @Test
        @DisplayName("null o vuota è considerata valida (nessun vincolo)")
        void nullOrBlankIsValid() {
            assertTrue(validator().validate(null).valid());
            assertTrue(validator().validate("").valid());
            assertTrue(validator().validate("   ").valid());
        }

        @Test
        @DisplayName("confronto semplice singolo campo")
        void simpleComparison() {
            SyntaxResult r = validator().validate("[lab_test] = '1'");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @Test
        @DisplayName("operatore AND tra due confronti")
        void andOperator() {
            SyntaxResult r = validator().validate("[lab_test] = '1' and [record_id] = '123'");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @Test
        @DisplayName("operatore OR tra due confronti, con [event-name] riservato")
        void orOperatorWithReservedEventName() {
            SyntaxResult r = validator().validate("[event-name] = 'c1_arm_1' or [lab_test] = '1'");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @Test
        @DisplayName("operatore NOT davanti ad un confronto")
        void notOperator() {
            SyntaxResult r = validator().validate("not [lab_test] = '1'");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @ParameterizedTest
        @DisplayName("tutti gli operatori di confronto supportati")
        @ValueSource(strings = {"=", "<>", "<", ">", "<=", ">="})
        void allComparisonOperators(String op) {
            SyntaxResult r = validator().validate("[record_id] " + op + " '1'");
            assertTrue(r.valid(), () -> "operatore '" + op + "' errori: " + r.errors());
        }

        @Test
        @DisplayName("parole chiave logiche case-insensitive (AND/OR maiuscolo)")
        void caseInsensitiveKeywords() {
            SyntaxResult r = validator().validate("[lab_test] = '1' AND [record_id] = '2' OR [event-name] = 'c1_arm_1'");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @Test
        @DisplayName("riferimento con scoping di evento [event][field] valido")
        void scopedEventFieldReference() {
            SyntaxResult r = validator().validate("[c1_arm_1][hlt_date] <> ''");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @Test
        @DisplayName("funzione datediff con i 5 argomenti attesi")
        void datediffFunctionValid() {
            SyntaxResult r = validator().validate(
                    "datediff([c1_arm_1][hlt_date],[c1_arm_1][chemotherapy],\"d\",\"dmy\",true) <> 2");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }

        @Test
        @DisplayName("espressione complessa reale fornita dall'utente (multi-evento, datediff, and/or annidati)")
        void complexRealWorldExpression() {
            String logic = "(([event-name] = 'c1_arm_1' and [c1_arm_1][hlt_date]<>'' and datediff ([c1_arm_1][hlt_date],[c1_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c4_arm_1' and [c4_arm_1][hlt_date]<>'' and datediff ([c4_arm_1][hlt_date],[c4_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c7_arm_1' and [c7_arm_1][hlt_date]<>'' and datediff ([c7_arm_1][hlt_date],[c7_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c10_arm_1' and [c10_arm_1][hlt_date]<>'' and datediff ([c10_arm_1][hlt_date],[c10_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c1_acp__fla_arm_1' and [c1_acp__fla_arm_1][hlt_date]<>'' and datediff ([c1_acp__fla_arm_1][hlt_date],[c1_acp__fla_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c2_acp__fla_arm_1' and [c2_acp__fla_arm_1][hlt_date]<>'' and datediff ([c2_acp__fla_arm_1][hlt_date],[c2_acp__fla_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c3_acp__fla_arm_1' and [c3_acp__fla_arm_1][hlt_date]<>'' and datediff ([c3_acp__fla_arm_1][hlt_date],[c3_acp__fla_arm_1][chemotherapy] ,\"d\",\"dmy\",true)<>2)\n"
                    + "or ([event-name] = 'c4_acp__fla_arm_1' and [c4_acp__fla_arm_1][hlt_date] <>'' and datediff ([c4_acp__fla_arm_1][hlt_date],[c4_acp__fla_arm_1][chemotherapy]  ,\"d\",\"dmy\",true)<>2))";

            SyntaxResult r = validator().validate(logic);
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
            assertTrue(r.errors().isEmpty());
        }

        @Test
        @DisplayName("riferimento a variabile riservata usata da sola, es. [event-name]")
        void reservedVariableAlone() {
            SyntaxResult r = validator().validate("[event-name]");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
        }
    }

    // ==================================================================
    // CRITICITA' / CASI NON VALIDI
    // ==================================================================
    @Nested
    @DisplayName("Criticità: espressioni sintatticamente non valide")
    class InvalidCases {

        @Test
        @DisplayName("parentesi tonde non bilanciate (manca la chiusura)")
        void unbalancedParenthesesMissingClose() {
            SyntaxResult r = validator().validate("([lab_test] = '1' and [record_id] = '2'");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("tonde")));
        }

        @Test
        @DisplayName("parentesi tonde non bilanciate (chiusura di troppo)")
        void unbalancedParenthesesExtraClose() {
            SyntaxResult r = validator().validate("[lab_test] = '1')");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("tonde")));
        }

        @Test
        @DisplayName("parentesi quadre non bilanciate: '[' senza ']'")
        void unbalancedSquareBrackets() {
            SyntaxResult r = validator().validate("[lab_test = '1'");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("quadre")));
        }

        @Test
        @DisplayName("stringa letterale non terminata (apice singolo mancante)")
        void unterminatedSingleQuoteString() {
            SyntaxResult r = validator().validate("[lab_test] = '1");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("Apice singolo")));
        }

        @Test
        @DisplayName("stringa letterale non terminata (doppio apice mancante) dentro datediff")
        void unterminatedDoubleQuoteString() {
            SyntaxResult r = validator().validate(
                    "datediff([c1_arm_1][hlt_date],[c1_arm_1][chemotherapy],\"d,\"dmy\",true) <> 2");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("Doppio apice")));
        }

        @Test
        @DisplayName("nome campo sconosciuto (non presente nella lista dei fieldName validi)")
        void unknownFieldName() {
            SyntaxResult r = validator().validate("[campo_inesistente] = '1'");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("campo") && e.contains("campo_inesistente")));
        }

        @Test
        @DisplayName("nome evento sconosciuto in un riferimento con scoping [event][field]")
        void unknownEventName() {
            SyntaxResult r = validator().validate("[evento_inesistente][hlt_date] <> ''");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("evento") && e.contains("evento_inesistente")));
        }

        @Test
        @DisplayName("segnala SIA il campo che l'evento sconosciuti nello stesso riferimento")
        void unknownEventAndFieldBothReported() {
            SyntaxResult r = validator().validate("[evento_x][campo_y] = '1'");
            assertFalse(r.valid());
            assertEquals(2, r.errors().size(), () -> "attesi 2 errori distinti: " + r.errors());
        }

        @Test
        @DisplayName("operatore di confronto non supportato ('==')")
        void invalidComparisonOperator() {
            SyntaxResult r = validator().validate("[lab_test] == '1'");
            assertFalse(r.valid());
        }

        @Test
        @DisplayName("operatore logico penzolante alla fine dell'espressione")
        void danglingLogicalOperatorAtEnd() {
            SyntaxResult r = validator().validate("[lab_test] = '1' and");
            assertFalse(r.valid());
        }

        @Test
        @DisplayName("doppio operatore logico consecutivo ('and and')")
        void doubleConsecutiveLogicalOperator() {
            SyntaxResult r = validator().validate("[lab_test] = '1' and and [record_id] = '2'");
            assertFalse(r.valid());
        }

        @Test
        @DisplayName("gruppo di parentesi vuoto senza operando")
        void emptyParenthesesGroup() {
            SyntaxResult r = validator().validate("()");
            assertFalse(r.valid());
        }

        @Test
        @DisplayName("token residuo dopo la fine di un'espressione altrimenti valida")
        void trailingGarbageAfterValidExpression() {
            SyntaxResult r = validator().validate("[lab_test] = '1' [record_id]");
            assertFalse(r.valid());
        }

        @Test
        @DisplayName("funzione datediff con un numero di argomenti errato")
        void datediffWrongArgumentCount() {
            SyntaxResult r = validator().validate("datediff([c1_arm_1][hlt_date],[c1_arm_1][chemotherapy]) <> 2");
            assertFalse(r.valid());
            assertTrue(r.errors().stream().anyMatch(e -> e.contains("datediff") && e.contains("5")));
        }

        @Test
        @DisplayName("carattere non valido nell'espressione")
        void invalidCharacter() {
            SyntaxResult r = validator().validate("[lab_test] = '1' # [record_id] = '2'");
            assertFalse(r.valid());
        }
    }

    // ==================================================================
    // CASI LIMITE (WARNING, non bloccanti)
    // ==================================================================
    @Nested
    @DisplayName("Casi limite: warning non bloccanti")
    class WarningCases {

        @Test
        @DisplayName("funzione sconosciuta genera un warning ma la sintassi resta valida")
        void unknownFunctionProducesWarningOnly() {
            SyntaxResult r = validator().validate("somma([record_id], [lab_test]) > 0");
            assertTrue(r.valid(), () -> "errori inattesi: " + r.errors());
            assertFalse(r.warnings().isEmpty());
            assertTrue(r.warnings().stream().anyMatch(w -> w.contains("somma")));
        }
    }
}

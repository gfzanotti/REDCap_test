package mi.istitutotumori.e_crf.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Validatore di SINTASSI per le espressioni di {@code branching_logic} di REDCap.
 * <p>
 * A differenza di {@link BranchingLogicValidator} (che verifica solo l'ESISTENZA
 * delle variabili referenziate rispetto ad una lista di variabili disponibili),
 * questa classe valuta la correttezza GRAMMATICALE dell'espressione:
 * <ul>
 *   <li>bilanciamento di parentesi tonde {@code ( )} e quadre {@code [ ]}</li>
 *   <li>bilanciamento di apici singoli/doppi per le stringhe letterali</li>
 *   <li>operatori logici {@code and} / {@code or} / {@code not} (case-insensitive)</li>
 *   <li>operatori di confronto {@code = <> < > <= >=}</li>
 *   <li>riferimenti a campo singoli {@code [fieldName]} oppure con scoping di evento
 *       {@code [event_name][fieldName]}</li>
 *   <li>chiamate a funzione note (es. {@code datediff(...)}) con controllo del numero
 *       di argomenti attesi</li>
 * </ul>
 * I nomi di campo e di evento vengono validati rispetto a due liste fornite dal
 * chiamante ({@code validFieldNames} e {@code validEventNames}); esiste inoltre un
 * insieme di nomi "riservati" REDCap (es. {@code event-name}) sempre accettati.
 */
public class BranchingLogicSyntaxValidator {

    private static final Logger log = LogManager.getLogger("bl_Logger");

    /** Variabili speciali REDCap sempre valide come riferimento singolo {@code [xxx]}. */
    public static final Set<String> RESERVED_FIELD_NAMES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "event-name", "survey-complete", "user-dag-label", "record-dag-label",
            "previous-event-name", "previous-instance", "current-instance"
    )));

    /** Funzioni note e relativo numero di argomenti atteso (-1 = non verificato). */
    private static final Map<String, Integer> KNOWN_FUNCTIONS = Map.of(
            "datediff", 5
    );

    private final Set<String> validFieldNames;
    private final Set<String> validEventNames;

    /**
     * Crea un validatore sintattico che conosce l'insieme di nomi di campo
     * e di evento validi nel contesto corrente (progetto REDCap).
     *
     * @param validFieldNames lista dei nomi di campo (variable_name) validi, può essere {@code null}
     * @param validEventNames lista dei nomi di evento validi, può essere {@code null}
     */
    public BranchingLogicSyntaxValidator(List<String> validFieldNames, List<String> validEventNames) {
        this.validFieldNames = validFieldNames == null ? Set.of() : new HashSet<>(validFieldNames);
        this.validEventNames = validEventNames == null ? Set.of() : new HashSet<>(validEventNames);
    }

    /** Esito della validazione sintattica: {@code errors} bloccano la validità, {@code warnings} no. */
    public record SyntaxResult(boolean valid, List<String> errors, List<String> warnings) {
        public static SyntaxResult ok() {
            return new SyntaxResult(true, List.of(), List.of());
        }
    }

    // ==================================================================
    // TOKENIZER
    // ==================================================================

    private enum TokType { VAR, STRING, NUMBER, LPAREN, RPAREN, COMMA, CMP, AND, OR, NOT, TRUE, FALSE, IDENT, EOF }

    private record Token(TokType type, String text, int pos) {}

    private static final Pattern TOK_PATTERN = Pattern.compile(
              "\\s+"
            + "|(?<VAR>\\[[^\\]\\[]*\\])"
            + "|(?<STR>'[^']*'|\"[^\"]*\")"
            + "|(?<NUM>-?\\d+(?:\\.\\d+)?)"
            + "|(?<CMP><>|<=|>=|=|<|>)"
            + "|(?<LP>\\()"
            + "|(?<RP>\\))"
            + "|(?<COMMA>,)"
            + "|(?<WORD>[A-Za-z_][A-Za-z0-9_]*)"
            + "|(?<UNKNOWN>.)"
    );

    private List<Token> tokenize(String input, List<String> errors) {
        List<Token> tokens = new ArrayList<>();
        Matcher m = TOK_PATTERN.matcher(input);
        while (m.find()) {
            if (m.group().isBlank()) {
                continue; // spazi/whitespace: ignorati
            }
            int pos = m.start();
            if (m.group("VAR") != null) {
                tokens.add(new Token(TokType.VAR, m.group("VAR"), pos));
            } else if (m.group("STR") != null) {
                tokens.add(new Token(TokType.STRING, m.group("STR"), pos));
            } else if (m.group("NUM") != null) {
                tokens.add(new Token(TokType.NUMBER, m.group("NUM"), pos));
            } else if (m.group("CMP") != null) {
                tokens.add(new Token(TokType.CMP, m.group("CMP"), pos));
            } else if (m.group("LP") != null) {
                tokens.add(new Token(TokType.LPAREN, "(", pos));
            } else if (m.group("RP") != null) {
                tokens.add(new Token(TokType.RPAREN, ")", pos));
            } else if (m.group("COMMA") != null) {
                tokens.add(new Token(TokType.COMMA, ",", pos));
            } else if (m.group("WORD") != null) {
                String w = m.group("WORD");
                switch (w.toLowerCase()) {
                    case "and" -> tokens.add(new Token(TokType.AND, w, pos));
                    case "or" -> tokens.add(new Token(TokType.OR, w, pos));
                    case "not" -> tokens.add(new Token(TokType.NOT, w, pos));
                    case "true" -> tokens.add(new Token(TokType.TRUE, w, pos));
                    case "false" -> tokens.add(new Token(TokType.FALSE, w, pos));
                    default -> tokens.add(new Token(TokType.IDENT, w, pos));
                }
            } else {
                errors.add("Carattere non valido alla posizione " + pos + ": '" + m.group() + "'");
            }
        }
        tokens.add(new Token(TokType.EOF, "", input.length()));
        return tokens;
    }

    /**
     * Sostituisce con spazi il contenuto delle stringhe letterali (tra apici),
     * in modo da poter contare parentesi/quadre "reali" ignorando quelle
     * eventualmente presenti dentro un letterale stringa.
     */
    private String maskStringLiterals(String s) {
        char[] chars = s.toCharArray();
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < chars.length; i++) {
            char c = chars[i];
            if (!inDouble && c == '\'') {
                inSingle = !inSingle;
                continue;
            }
            if (!inSingle && c == '"') {
                inDouble = !inDouble;
                continue;
            }
            if (inSingle || inDouble) {
                if (c == '[' || c == ']' || c == '(' || c == ')') {
                    chars[i] = ' ';
                }
            }
        }
        return new String(chars);
    }

    // ==================================================================
    // PARSER (recursive descent)
    // ==================================================================

    private static class ParseException extends RuntimeException {
        ParseException(String msg) { super(msg); }
    }

    private List<Token> tokens;
    private int pos;
    private List<String> errors;
    private List<String> warnings;

    /**
     * Valida la sintassi della branching_logic fornita.
     * Una branching_logic nulla o vuota è considerata valida (nessun vincolo).
     */
    public SyntaxResult validate(String branchingLogic) {
        List<String> localErrors = new ArrayList<>();
        List<String> localWarnings = new ArrayList<>();

        if (branchingLogic == null || branchingLogic.isBlank()) {
            return SyntaxResult.ok();
        }

        String logic = branchingLogic.trim();
        log.debug("Validazione sintattica branching logic: {}", logic);

        // --- pre-check: bilanciamento apici (sull'intera stringa originale) ---
        long singleQuotes = logic.chars().filter(c -> c == '\'').count();
        long doubleQuotes = logic.chars().filter(c -> c == '"').count();
        if (singleQuotes % 2 != 0) {
            localErrors.add("Apice singolo (') non bilanciato: stringa letterale non terminata.");
        }
        if (doubleQuotes % 2 != 0) {
            localErrors.add("Doppio apice (\") non bilanciato: stringa letterale non terminata.");
        }

        // --- pre-check: bilanciamento parentesi/quadre (ignorando il contenuto delle stringhe) ---
        String masked = maskStringLiterals(logic);
        long openSq = masked.chars().filter(c -> c == '[').count();
        long closeSq = masked.chars().filter(c -> c == ']').count();
        if (openSq != closeSq) {
            localErrors.add("Parentesi quadre [ ] non bilanciate.");
        }
        long openP = masked.chars().filter(c -> c == '(').count();
        long closeP = masked.chars().filter(c -> c == ')').count();
        if (openP != closeP) {
            localErrors.add("Parentesi tonde ( ) non bilanciate.");
        }

        if (!localErrors.isEmpty()) {
            return new SyntaxResult(false, List.copyOf(localErrors), List.copyOf(localWarnings));
        }

        this.tokens = tokenize(logic, localErrors);
        if (!localErrors.isEmpty()) {
            return new SyntaxResult(false, List.copyOf(localErrors), List.copyOf(localWarnings));
        }

        this.pos = 0;
        this.errors = localErrors;
        this.warnings = localWarnings;

        try {
            parseExpression();
            if (!check(TokType.EOF)) {
                localErrors.add("Token inatteso dopo la fine dell'espressione: '" + peek().text()
                        + "' alla posizione " + peek().pos());
            }
        } catch (ParseException e) {
            localErrors.add(e.getMessage());
        }

        return new SyntaxResult(localErrors.isEmpty(), List.copyOf(localErrors), List.copyOf(localWarnings));
    }

    private Token peek() { return tokens.get(pos); }
    private boolean check(TokType t) { return peek().type() == t; }
    private Token advance() { return tokens.get(pos++); }

    private Token expect(TokType t, String what) {
        if (!check(t)) {
            throw new ParseException("Atteso " + what + " ma trovato '" + peek().text()
                    + "' alla posizione " + peek().pos());
        }
        return advance();
    }

    // expression := orExpr
    private void parseExpression() {
        parseOr();
    }

    // orExpr := andExpr (OR andExpr)*
    private void parseOr() {
        parseAnd();
        while (check(TokType.OR)) {
            advance();
            parseAnd();
        }
    }

    // andExpr := notExpr (AND notExpr)*
    private void parseAnd() {
        parseNot();
        while (check(TokType.AND)) {
            advance();
            parseNot();
        }
    }

    // notExpr := NOT notExpr | primary
    private void parseNot() {
        if (check(TokType.NOT)) {
            advance();
            parseNot();
        } else {
            parsePrimary();
        }
    }

    // primary := '(' expression ')' | comparison
    private void parsePrimary() {
        if (check(TokType.LPAREN)) {
            advance();
            parseExpression();
            expect(TokType.RPAREN, "')' di chiusura");
        } else {
            parseComparison();
        }
    }

    // comparison := operand (CMP operand)?
    private void parseComparison() {
        parseOperand();
        if (check(TokType.CMP)) {
            advance();
            parseOperand();
        }
    }

    // operand := variableRef | STRING | NUMBER | TRUE | FALSE | functionCall | '(' expression ')'
    private void parseOperand() {
        Token t = peek();
        switch (t.type()) {
            case VAR -> parseVariableRef();
            case STRING, NUMBER, TRUE, FALSE -> advance();
            case IDENT -> parseFunctionCall();
            case LPAREN -> {
                advance();
                parseExpression();
                expect(TokType.RPAREN, "')' di chiusura");
            }
            default -> throw new ParseException("Atteso un operando (variabile, stringa, numero o funzione) ma trovato '"
                    + t.text() + "' alla posizione " + t.pos());
        }
    }

    // variableRef := VAR VAR?   -> [fieldName]  oppure  [eventName][fieldName]
    private void parseVariableRef() {
        Token first = expect(TokType.VAR, "riferimento a variabile '[nomeCampo]'");
        String firstName = extractVarName(first.text());

        if (check(TokType.VAR)) {
            // riferimento con scoping di evento: [eventName][fieldName]
            Token second = advance();
            String fieldName = extractVarName(second.text());
            String eventName = firstName;

            if (!validEventNames.contains(eventName) && !RESERVED_FIELD_NAMES.contains(eventName)) {
                errors.add("Nome evento sconosciuto: '" + eventName + "' nel riferimento [" + eventName + "][" + fieldName + "]");
            }
            if (!validFieldNames.contains(fieldName) && !RESERVED_FIELD_NAMES.contains(fieldName)) {
                errors.add("Nome campo sconosciuto: '" + fieldName + "' nel riferimento [" + eventName + "][" + fieldName + "]");
            }
        } else {
            // riferimento singolo: [fieldName] (o keyword riservata / nome evento usato da solo, es [event-name])
            if (!validFieldNames.contains(firstName)
                    && !RESERVED_FIELD_NAMES.contains(firstName)
                    && !validEventNames.contains(firstName)) {
                errors.add("Nome campo/variabile sconosciuto: '" + firstName + "'");
            }
        }
    }

    private String extractVarName(String bracketed) {
        return bracketed.substring(1, bracketed.length() - 1).trim();
    }

    // functionCall := IDENT '(' (operand (',' operand)*)? ')'
    private void parseFunctionCall() {
        Token fn = expect(TokType.IDENT, "nome funzione");
        String fname = fn.text().toLowerCase();
        expect(TokType.LPAREN, "'(' dopo il nome della funzione '" + fn.text() + "'");

        int argCount = 0;
        if (!check(TokType.RPAREN)) {
            parseOperand();
            argCount++;
            while (check(TokType.COMMA)) {
                advance();
                parseOperand();
                argCount++;
            }
        }
        expect(TokType.RPAREN, "')' di chiusura della funzione '" + fn.text() + "'");

        Integer expectedArgs = KNOWN_FUNCTIONS.get(fname);
        if (expectedArgs == null) {
            warnings.add("Funzione sconosciuta: '" + fn.text() + "' (argomenti non verificati)");
        } else if (expectedArgs >= 0 && argCount != expectedArgs) {
            errors.add("La funzione '" + fn.text() + "' richiede " + expectedArgs
                    + " argomenti, ma ne sono stati trovati " + argCount);
        }
    }
}

# CriteriaInstrument – Strumento "Criteria"

## Scopo
Costruisce lo strumento REDCap **"Criteria"** (criteri di esclusione e di inclusione)
a partire dall'export record dell'API REDCap, in formato *long*:

```json
[
  { "record": "10", "field_name": "ec_present", "value": "1" },
  { "record": "10", "field_name": "ec_1", "value": "Emergency surgery or palliative procedures" },
  { "record": "10", "field_name": "ic_present", "value": "1" },
  { "record": "10", "field_name": "ic_1", "value": "Age ≥18 years" }
]
```

## Mappatura Field
| Attributo `Field`   | Origine                         |
|---------------------|---------------------------------|
| `fieldName`         | `field_name` (es. `ec_1`)       |
| `fieldLabel`        | `value` (testo del criterio)    |
| `fieldType`         | `"yesno"` (Yes/No di REDCap)    |
| `formName`          | nome dell'instrument ("Criteria") |

## Regole
1. **Flag di presenza**: un gruppo (`ec` o `ic`) è incluso solo se `ec_present` / `ic_present` vale `"1"`.
2. I flag `*_present` **non** diventano field.
3. Le voci con `value` vuoto vengono ignorate.
4. Duplicati di `field_name` (es. export di più record): resta la prima occorrenza.
5. Input `null` o non array: instrument vuoto (nessuna eccezione).

## File coinvolti
- `src/main/java/mi/istitutotumori/e_crf/CriteriaInstrument.java` – **nuova** classe, implementa `AbstractInstrument`.
- `src/main/java/mi/istitutotumori/e_crf/InstrumentFactory.java` – nuovo caso `"criteria"` in `createInstrument(...)`, metodo `createCriteriaInstrument(...)`.
- `src/test/java/mi/istitutotumori/e_crf/CriteriaInstrumentTest.java` – **nuovo** test JUnit 5 (non richiede l'API REDCap).
- `docs/CRITERIA_INSTRUMENT.md` – questo documento.

## Utilizzo
```java
JsonNode export = ...; // array JSON dell'export record
AbstractInstrument criteria = InstrumentFactory.createInstrument("criteria", "Criteria", export);
// oppure direttamente
AbstractInstrument criteria2 = new CriteriaInstrument("Criteria", export); // package-private
```

Aggiunta al progetto:
```java
builder.addInstrument("criteria", "Criteria", export);
```

## Integrazione nel flusso TAB "Standard"
Il ComboBox `surveyName` di `StandardController` attiva il ramo Criteria in `StandardRunnerService`:

| Valore `surveyName`          | Contenuto dell'instrument "Criteria"       |
|------------------------------|--------------------------------------------|
| `survey_inclusion_criteria`  | solo criteri di inclusione (`ic_*`)        |
| `survey_exclusion_criteria`  | solo criteri di esclusione (`ec_*`)        |

Procedura (`buildCriteriaInstruments()`):
1. `ApiService.getSurveyRecord(recordId, surveyName)` recupera l'export del record;
2. `filterCriteriaRows(...)` mantiene solo le righe del gruppo (`ic_` / `ec_`);
3. `InstrumentFactory.createInstrument("criteria", "Criteria", ...)` costruisce l'instrument (se non ha field, non viene aggiunto);
4. il progetto è INIT + Criteria; poi il flusso comune applica "crea nuovo progetto" o "accoda a progetto esistente" e l'output CSV / API.

Nome file di output: `InclusionCriteriaBundle_<data>.csv` / `ExclusionCriteriaBundle_<data>.csv`.

## Note
- `Field` applica `sanitize()` alle label: i caratteri accentati vengono convertiti in entità HTML.
- Il costruttore è package-private, come `StandardInstrument`; l'uso previsto è tramite `InstrumentFactory`.
- `buildStandardBundle` non è usato: cerca `form_name` nel JSON, che in questo export non esiste.

# TddBetterSolution – export multi-form, merge e import in REDCap

## 1. Obiettivo

Estrarre il record `RECORD_ID` (costante `4it3YNYNY`) da più form delle survey, unirlo in un unico record
e importarlo nel progetto REDCap indicato da `PROGETTO_DESTINAZIONE` (`testGian_2`),
assegnando al record il form ad hoc `survey_record` con descrizione `Survey Record`.

## 2. Processo

| Fase | Metodo | Descrizione |
|------|--------|-------------|
| Export | `buildCombinedRecord(recordId)` | Per ogni form in `SURVEY_FORM` (`survey_introduzione`, `survey_registration`) chiama `ApiService.getSurveyRecord(recordId, form)` (progetto sorgente configurato nel layer API). |
| Merge | `mergeRecords(recordId, records)` | Unisce i campi in un solo oggetto. `record_id` è quello richiesto. Se un campo compare in più form con valori diversi vince l'ultimo, con avviso in console. Record `null` o non oggetto sono ignorati. Aggiunge il marker `survey_record = "Survey Record"`. |
| Verifica | `hasSurveyData(record)` | Import saltato (`assumeTrue`) se non ci sono campi oltre a `record_id` e al marker. |
| Filtro | `keepOnlyFields(record, allowed)` | Mantiene solo i campi presenti nel data dictionary del progetto di destinazione (`fieldNamesOf(token)`); gli altri vengono segnalati in console. |
| Serializzazione | `toImportPayload(record)` | Produce un array JSON con un solo record (formato richiesto dall'import REDCap). |
| Import | `importRecord(record)` | Recupera il token di `PROGETTO_DESTINAZIONE` da `YamlConfig.getToken(...)`, filtra i campi e chiama `ApiService.setRecord(token, "json", payload)`. |

## 3. Modifiche a `src/test/java/mi/istitutotumori/tdd/TddBetterSolution.java`

- Aggiunte le costanti `COMBINED_FORM = "survey_record"` e `COMBINED_DESCRIPTION = "Survey Record"`.
- Nuovi metodi statici package-private: `buildCombinedRecord`, `mergeRecords`, `hasSurveyData`, `keepOnlyFields`, `fieldNamesOf`, `toImportPayload`, `importRecord`.
- Non esistono più `@BeforeAll`/`@AfterAll`: ogni test è autonomo e chiama direttamente i metodi necessari.
- Rimosso il metodo `test()` con `fail("Not yet implemented")`.

## 4. Test (in `TddBetterSolution.java`)

La classe `TddBetterSolutionTest` è stata eliminata: i test sono ora in `TddBetterSolution`.
Nessun mock: Mockito non è usato. Sono presenti due tipi di test. Ogni test è autonomo (nessun `@BeforeAll`/`@AfterAll`), quindi i test di logica pura non chiamano REDCap.

**Logica pura (senza REDCap)**

| Test | Verifica |
|------|----------|
| `mergeRecords_combina_i_campi_di_piu_form_in_un_solo_record` | Campi di form diversi nel record unico |
| `mergeRecords_imposta_il_record_id_richiesto` | `record_id` uguale a quello richiesto |
| `mergeRecords_aggiunge_il_form_survey_record_con_descrizione` | Marker `survey_record = Survey Record` |
| `mergeRecords_ignora_record_null_o_non_oggetto` | `null` e array JSON ignorati |
| `mergeRecords_ultimo_form_vince_in_caso_di_conflitto` | Conflitto risolto a favore dell'ultimo form |
| `mergeRecords_senza_record_produce_solo_record_id_e_marker` | Input vuoto: solo `record_id` e marker |
| `hasSurveyData_false_se_non_ci_sono_dati_delle_survey` | Guardia di import: nessun dato |
| `hasSurveyData_true_se_ci_sono_campi_delle_survey` | Guardia di import: dati presenti |
| `keepOnlyFields_mantiene_solo_i_campi_presenti_nel_progetto` | Filtro: campi non presenti nel progetto e marker esclusi |

| `toImportPayload_produce_un_array_json_con_un_solo_record` | Payload = array con un oggetto |
| `costanti_del_progetto_e_del_form_combinato` | Valori di `PROGETTO_DESTINAZIONE`, `COMBINED_FORM`, `COMBINED_DESCRIPTION` |

**Reali (chiamate a REDCap)**

| Test | Verifica |
|------|----------|
| `buildCombinedRecord_reale_esporta_e_combina_i_form` | Export reale dei form e merge: `record_id` e marker presenti |
| `importRecord_reale_importa_il_record_nel_progetto_di_destinazione` | Import reale in `testGian_2`; saltato (`assumeTrue`) se non ci sono dati |

## 5. Esecuzione

- Solo logica: `mvn test -Dtest=TddBetterSolution#mergeRecords*+hasSurveyData*+keepOnlyFields*+toImportPayload*+costanti*`
- Completo (inclusi i test reali): `mvn test -Dtest=TddBetterSolution`
  **Attenzione**: il test di import scrive dati su REDCap nel progetto `testGian_2` (pid 463).

## 6. Note

1. **Form `survey_record`**: il payload di import contiene solo i campi presenti nel data dictionary di `testGian_2` (letti con `fieldNamesOf`, filtrati con `keepOnlyFields`). Il campo `survey_record` e i campi `*_complete` dei form sorgente non esistono nel progetto di destinazione: vengono esclusi con un messaggio in console. Per avere il marker nel progetto va creato il campo `survey_record` in `testGian_2`.
2. **Conflitti tra form**: i campi con lo stesso nome vengono sovrascritti dall'ultimo form (`registration`).
3. **Cache**: `ApiService.setRecord` svuota la cache dei record dopo l'import.
4. **Import distruttivo**: sovrascrive i valori del record `RECORD_ID` (`4it3YNYNY`) nel progetto di destinazione.
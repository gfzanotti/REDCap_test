# Storico delle rifattorizzazioni – e_crf

> Documento unificato di `REFACTORING_HISTORY.md`, `REFACTORING_HISTORY_2.md` e `REFACTORING_REPORT.md`. Il contenuto di `HISTORY` era ripetuto per intero in `HISTORY_2`, quindi compare una sola volta. I numeri di versione (v1.1.2) sono storici. Per lo stato corrente vedi `docs/DEPLOYMENT.md` (sez. 4), `TEST_SCENARIOS.md` e `REFACTORING_SUMMARY.md`.

---

## Parte A – Caricamento esterno della configurazione (v1.1.2)

### A.1 Obiettivo
La rifattorizzazione ha l’obiettivo di rendere configurabile dall’esterno la lista delle variabili non-bloccanti utilizzata da `BranchingLogicValidator`.

In precedenza, tale lista era definita direttamente nel codice Java e i file JSON/CSV di configurazione si trovavano nelle risorse incluse nel JAR. La modifica consente invece di leggere la configurazione da file esterni, collocati nella directory di deployment, senza dover ricompilare l’applicazione ogni volta che cambia la lista, invece di averla hard-coded (`Set.of("event-name")`) o compilata come risorsa.
La configurazione rimane quindi separata dal codice applicativo e può essere modificata senza ricostruire il JAR. Poiché i file vengono letti una sola volta durante il caricamento della classe, le modifiche diventano effettive dopo il riavvio dell’applicazione.

### A.2 Struttura del progetto

| | Prima | Dopo |
|---|---|---|
| Posizione file | `src/main/resources/` (dentro il JAR) | `file_di_servizio/` (esterna), copiata in `target/file_di_servizio/` durante la build |
| Contenuto | `non_blocking_vars.json` e `.csv` | gli stessi due file, più `README_DEPLOYMENT.md` |

### A.3 Modifiche
- **`BranchingLogicValidator.java`**: il campo è inizializzato da `loadNonBlockingSet()`, che scrive nel log il percorso effettivamente usato.
- **`pom.xml`**: risorsa Maven che copia `file_di_servizio/` in `target/` durante `mvn package` (`targetPath ../file_di_servizio`, `filtering false`).
- **`BranchingLogicValidatorTest.java`** (nuovo): 8 test, tutti verdi.
- Nuova documentazione: `docs/DEPLOYMENT.md` e `file_di_servizio/README_DEPLOYMENT.md`.

### A.4 Gerarchia di ricerca

1. `./file_di_servizio/non_blocking_vars.json`
2. `./file_di_servizio/non_blocking_vars.csv`
3. `./non_blocking_vars.json` (fallback root)
4. `./non_blocking_vars.csv` (fallback root)
5. Se nessun file valido viene trovato, viene utilizzato il fallback predefinito Set.of("event-name").

La working directory è `user.dir`. I file sono letti una sola volta al caricamento della classe: la modifica non richiede rebuild, ma serve riavviare l'app.

### A.5 Problemi risolti
- I file in `file_di_servizio/` non venivano letti. Ora la cartella ha la priorità.
- In Eclipse il caricamento non funzionava. Ora funziona senza configurazione, perché la working directory è la root del progetto.
- I file solo in root non venivano trovati. Ora c'è il fallback in root, che garantisce la retrocompatibilità.

### A.6 Scenari supportati e deployment

| Scenario | Struttura | Esito |
|---|---|---|
| Produzione (consigliato) | JAR + `file_di_servizio/` | OK |
| Produzione (legacy) | JAR + file in root | OK |
| Eclipse | progetto con `file_di_servizio/` | OK |
| Nessun file | solo JAR | OK (fallback hard-coded) |

Lancio in produzione: `cd /deployment && java -jar e_crf-1.1.2.jar`.

### A.7 Test (8, `Failures: 0, Errors: 0`)
Verificano il parsing JSON e CSV, il caricamento da `file_di_servizio/` (JSON e CSV), la priorità su root (JSON e CSV), il fallback a root con cartella vuota e il fallback hard-coded.

### A.8 Comandi utili
```powershell
mvn clean package                              # build completo
mvn clean package -DskipTests                  # build veloce
mvn test -Dtest=BranchingLogicValidatorTest    # solo questa classe
mvn test                                       # tutti i test
```

### A.9 File rifattorizzati

| File | Modifica |
|---|---|
| `BranchingLogicValidator.java` | refactoring del caricamento |
| `BranchingLogicValidatorTest.java` | nuovo |
| `pom.xml` | risorsa di copia |
| `file_di_servizio/non_blocking_vars.{json,csv}` | nuovi |
| `file_di_servizio/README_DEPLOYMENT.md`, `docs/DEPLOYMENT.md` | nuove guide |

**Esito:** build e test OK (`target/e_crf-1.1.2.jar`, `target/file_di_servizio/` presente).

---

## Parte B – Layer API REDCap

Riferimento: REDCap Knowledge Base (https://bdeveer.github.io/REDCap_KB_RAG/): RC-API-01, RC-IMP-01, RC-USER-01.

### B.1 Esito delle verifiche

| Verifica | Esito |
|---|---|
| Endpoint `/api/` non versionato, POST, `format` esplicito | OK |
| Export Records (`records[0]`, `forms[0]`, `type=flat/eav`), uso dei variable name | OK |
| Export flat restituisce un array (1 riga) | gestito in `ApiService.firstRow` |
| Status HTTP | **corretto** (prima ignorato) |
| Errore REDCap `{"error": ...}` | **corretto**, controllo uniforme |
| Token e payload nei log | **corretto**, non vengono più stampati |
| Verifica SSL | OK di default, ma l'endpoint attuale è HTTP (vedi D.1) |
| Import Metadata / User Roles | parametri invariati (vedi D.3) |

### B.2 Modifiche per classe

- **`config.yml` / `YamlConfig`**: nuova chiave `redcap_api_url` e metodo `getApiUrl()`. Il valore è invariato e c'è un fallback alla URL precedente.
- **`AbstractApiRedcap`**:
  - Default come costanti `protected static final`, prima erano campi statici mutabili condivisi.
  - Avviso su stdout se la URL non è HTTPS.
  - `doPost()` dichiara `throws IOException` e lancia per status non 2xx includendo il corpo della risposta.
  - Client e response sono chiusi con try-with-resources.
  - Il log contiene solo `content`, `action`, `format` e status, senza payload né token.
  - Rimossi i campi morti. L'istanza è monouso (Javadoc).
- **`ApiMetaData`**: nessuna dipendenza dai campi statici ereditati. Costruttori con firma unica; le factory `surveyInstrumentList`, `surveyMetaData` e `standardToolsMetaData` sono invariate. L'import usa `content=metadata`, `action=import`, `data`, `returnFormat=json`.
- **`ApiRecord`**: costruttore unico con parametri espliciti. Factory `surveyRecord` (flat) e `surveyRecordEav` invariate.
- **`ApiUserRights`**: eliminati i parametri `fields` e `forms` sempre nulli. `action=import` è impostata solo se `data` è valorizzato.
- **`ApiService`**:
  - Controllo uniforme (`checkBody`, `parseJson`, `checkImportResponse`) su tutti i metodi, che prima non controllavano tutti gli errori REDCap.
  - `setMetadata` svuota `metaCache` dopo l'import, così la cache non restituisce più dati obsoleti.
  - Cache `ConcurrentHashMap` con prefissi `FLAT:`, `EAV:`, `SURVEY_META:`.
  - Rimossi la cache morta in `getMetadata` e il `println` del CSV.
  - Firme pubbliche invariate, tranne `IOException` al posto di `Exception`.

### B.3 Test
- `mvn -o -DskipTests test-compile`: BUILD SUCCESS.
- `mvn -o test -Dtest=ApiServiceTestMock`: 7 test, 0 failure (solo mock).
- Non eseguiti perché chiamano il server REDCap reale: `ApiServiceIntegrationTest`, `RunnerServiceTest`, `StandardRunnerServiceTest` e i test `tdd/*`.

---

## Parte C – Tab Standard (`StandardRunnerService`)

- **Record ID unico**: `record_id` esiste solo nell'instrument "Record ID" (`InitInstrument`, `form_1` nel progetto esistente).
  - `garantisciRecordIdUnico` lo rimuove dagli altri instrument, lo registra in "DOPPIONI ELIMINATI", aggiunge `form_1` in testa se manca e scarta gli instrument rimasti vuoti.
  - `isRecordIdInstrument` riconosce "Record ID" e `form_1`.
  - Vale sia per un nuovo progetto sia per "accoda a progetto esistente".
- **Doppioni tra instrument**: `rimuoviFieldDuplicati` elimina i field ripetuti tra i nuovi instrument. `configsurvey` è esaminato per ultimo e perde i doppioni.
- **Accodamento a progetto esistente** (`mergeEvitandoFieldEsistenti`):
  - Gli instrument da accodare hanno precedenza: un field già presente viene tolto dall'instrument esistente e mantenuto nel nuovo (eccezione: `record_id`).
  - Corregge il caso in cui `Criteria` era scartato perché i suoi `ic_*`/`ec_*` erano già in `configsurvey`.
  - Gli instrument senza field residui vanno in "STRUMENTI NON ACCODATI".
- **Instrument `config_from_survey`**:
  - Se `config.yml` contiene una lista di field con chiave uguale a `import_config_instrument`, l'instrument è costruito solo con quei field (`YamlConfig.getStringList`).
  - Lista vuota o assente: tutti i valori della survey, esclusi `survey_lab_data` e `record_id`.
  - Il filtro vale anche per il riepilogo delle variabili oltre 26 caratteri.
- **Gruppi e criteri**:
  - `buildGroupInstruments`: estrazione unica del record tramite `SurveyConfigSnapshot`. Il gruppo standard usa `survey_strumento_standard` e `survey_questionnaires`. Il gruppo criteri usa `survey_inclusion_criteria` e `survey_exclusion_criteria`, con instrument `Criteria` e prefissi `ic_`/`ec_`.
  - `buildCriteriaInstruments` (survey criteri singola): export EAV, solo le righe del gruppo richiesto.

---

## Parte D – Punti aperti e proposte (non eseguiti)

1. **HTTP**: l'endpoint è `http://`. La KB raccomanda HTTPS con validazione del certificato. Impostare `redcap_api_url: "https://..."` appena il server lo supporta; il codice già avvisa.
2. **Token in chiaro in `config.yml`**: la KB lo sconsiglia. Proposta: variabili d'ambiente o file escluso da git.
3. **`RunnerServiceUtils`**: i due costruttori duplicano l'export dei metadata e il filtro per form. Proposta: metodo privato comune, rimandato in assenza di test di integrazione.
4. **Modello `InstrumentsProj`, builder, `SanitizerApi`**: nessuna modifica, nessun errore API rilevato.
5. **Record inesistente**: `firstRow` restituisce un oggetto vuoto, quindi i chiamanti devono controllarlo prima di costruire gli instrument.
6. **`config_from_survey`**: i field in lista ma assenti nella survey sono ignorati senza avviso.

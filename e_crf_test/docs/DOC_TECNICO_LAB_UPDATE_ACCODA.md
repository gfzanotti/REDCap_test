# Documento tecnico – TAB Laboratorio: processi "accoda a progetto esistente" e "UPDATE (draft project)"

Data: 25.11.2026
Ambito: package `mi.istitutotumori.app` (sotto-package `app.controller` e `app.service`), con riferimenti alla factory e agli instrument in `mi.istitutotumori.e_crf`.

---

## 1. Contesto

Il TAB Laboratorio (`LabController` / `LabRunnerService`) produce instrument da importare in un progetto REDCap. Oltre alla creazione di un nuovo progetto, offre due modalità di scrittura su un progetto già esistente:

| Scelta (combo `comboSceltaProgetto`) | Metodo di merge (service) |
|---|---|
| `accoda a progetto esistente` | `RunnerServiceUtils.getMergedInstList(existing, adding)` |
| `UPDATE (draft project)` | `RunnerServiceUtils.getUpdateProj(existing, update)` |

Il TAB Standard (`StandardRunnerService`) gestisce lo stesso caso con regole più restrittive sul campo `record_id`. Per uniformare il comportamento, le regole sono state spostate in una classe comune.

---

## 2. Problema riscontrato

### 2.1 Sintomo tecnico

Nei due processi del laboratorio il progetto risultante **non garantiva** le due condizioni seguenti, che invece il TAB Standard garantisce:

1. il field `record_id` compare **una sola volta**, nell'instrument del Record ID (`form_1` nei progetti esistenti, "Record ID" nei nuovi);
2. l'instrument del Record ID è **sempre presente** e in testa al progetto.

Il merge veniva restituito così com'era, senza alcun controllo finale. Il risultato dipendeva quindi dal contenuto del progetto di destinazione.

> Nota: il messaggio di errore esatto restituito da REDCap non è incluso in questo documento. Se disponibile, va aggiunto alla sezione 6 per la verifica di regressione.

### 2.2 Cause (analisi del codice prima della correzione)

- **`LabRunnerService.processInstrumentMerge`** restituiva direttamente il risultato di `getMergedInstList` / `getUpdateProj`, senza passare da nessun controllo sul `record_id`.
- **`RunnerServiceUtils.getUpdateProj`** svuotava i field dei soli instrument di laboratorio nel progetto esistente (lista fissa `dati_laboratorio`, `configurazione_dati_laboratorio`, `laboratory_data`, `configuration_of_lab_data`), ma **manteneva nel risultato anche gli instrument rimasti senza field**. Il risultato poteva quindi contenere instrument vuoti.
- **Il controllo sul `record_id` era presente solo nello Standard** (metodo privato `garantisciRecordIdUnico` in `StandardRunnerService`). Il laboratorio non poteva beneficiarne.
- Il costruttore di `RunnerServiceUtils` rimuove dal nuovo progetto l'instrument "Record ID" per nome, ma non verifica i `record_id` già presenti negli altri instrument del progetto di destinazione.

---

## 3. Correzione applicata

### 3.1 Refactoring: logica comune in `BaseRunnerService`

La logica è stata spostata nella classe astratta `BaseRunnerService`, da cui derivano tutti i TAB (Standard e Laboratorio):

| Elemento | Descrizione |
|---|---|
| `RECORD_ID = "record_id"` | Costante comune, `protected static final`. |
| `doppioniRimossi` | Lista `protected`, riempita dai controlli e riportata in `getAdditionalInfo()`. |
| `isRecordIdInstrument(inst)` | `true` se il nome dell'instrument è "Record ID" (`InitInstrument`) oppure `form_1`. |
| `garantisciRecordIdUnico(project)` | Metodo `protected`, usato da tutti i TAB che accodano o aggiornano instrument. |

Il metodo `garantisciRecordIdUnico` esegue, nell'ordine:

1. se manca l'instrument del Record ID, lo aggiunge in testa al progetto (`InitInstrument.getInit()`);
2. per ogni altro instrument, rimuove i field `record_id`, registrando la rimozione in `doppioniRimossi`;
3. scarta gli instrument rimasti senza field.

`StandardRunnerService` ha perso le proprie copie di questi membri e usa quelle della base, senza variazioni di comportamento.

### 3.2 Applicazione al TAB Laboratorio (`LabRunnerService.processInstrumentMerge`)

```
accoda a progetto esistente  ->  garantisciRecordIdUnico( getMergedInstList(existing, adding) )
UPDATE (draft project)       ->  garantisciRecordIdUnico( getUpdateProj(existing, update) )
```

In `getAdditionalInfo()` del laboratorio è stata aggiunta la riga:

```
DOPPIONI ELIMINATI (record_id presente in form_1): <elenco oppure "nessuno">
```

### 3.3 Controller

`LabController` non contiene logica di merge: si limita a raccogliere i parametri della GUI (`LabParameters`). Non è stato modificato.

---

## 4. Instrument `config_from_survey` (configurazione da survey)

### 4.1 Ruolo

`config_from_survey` è l'instrument di **configurazione delle survey** creato dal TAB **Standard** in modalità gruppo (`params.isGroupMode()`, metodo `buildGroupInstruments`). Contiene, come variabili, i valori di configurazione del record sorgente (una variabile per campo). **Non viene costruito dal TAB Laboratorio**, che usa invece `configlabdata` (sezione 5).

Il suo nome è letto da `config.yml`, chiave `import_config_instrument`:

```yaml
import_config_instrument: "config_from_survey"
```

Il nome dell'instrument può quindi essere cambiato senza modificare il codice.

### 4.2 Costruzione: passi

1. **Estrazione unica** – `SurveyConfigSnapshot.fetch(recordId)`:
   - legge il record sorgente con `ApiService.getSurveyRecord(recordId, null)`;
   - legge il data dictionary con `ApiService.getSurveyMetadataAll()` e crea la mappa `campo -> form_name`;
   - se il record non esiste o è vuoto, lancia `IllegalArgumentException`.
2. **Selezione dei campi** – `snapshot.configurationFieldNames()`:
   - considera solo i valori il cui instrument di appartenenza è noto (`formOf`), **escluso** `survey_lab_data` (`LAB_SURVEY`);
   - esclude `record_id`;
   - normalizza il nome: `campo___opzione` diventa `campo_opzione` (REDCap non ammette il triplo underscore);
   - elimina i doppioni (set ordinato per apparizione);
   - scarta i nomi con più di **26 caratteri** (`MAX_FIELD_NAME_LENGTH`). Questi nomi sono riportati da `fieldNamesTooLong()` e segnalati nel riepilogo come "VARIABILI ELIMINATE".
3. **Filtro di configurazione** – whitelist in `config.yml`:
   - la chiave di `config.yml` ha lo **stesso nome dell'instrument** (es. `config_from_survey:`) e contiene la lista dei field name da includere;
   - se la lista è **vuota o assente**, vengono usati tutti i campi del passo 2;
   - se la lista è presente, ai campi del passo 2 viene applicato il filtro `whitelist::contains` (e lo stesso filtro alla lista dei nomi troppo lunghi).
4. **Costruzione dell'instrument** – `InstrumentFactory.createInstrument("configsurvey", configName, configFields)`:
   - crea una `ConfigurationSurveyInstrument` con un `Field` per ogni nome;
   - ogni field ha `field_type = text`, `form_name = configName`.
5. **Posizione nel progetto** – l'instrument viene aggiunto dopo `init` (Record ID).
6. **Deduplica** – in `rimuoviFieldDuplicati` l'instrument di configurazione è esaminato **per ultimo**: è il più generico e perde i field già presenti in altri instrument (es. `ic_*`, `ec_*`, `adverse_events`, `sae`), a favore di `Criteria` e degli strumenti standard.
7. **Record ID** – `garantisciRecordIdUnico` (sezione 3.1) viene applicato al risultato finale.

### 4.3 Configurazione in `config.yml`

| Chiave | Uso |
|---|---|
| `import_config_instrument` | Nome (Form Name) dell'instrument di configurazione. Se assente o vuoto, il TAB Standard in gruppo lancia `IllegalStateException`. |
| `config_from_survey` (lista) | Whitelist dei field name. Lista vuota o assente = tutti i campi estratti. |
| `export_progetto`, `export_record_id`, `export_forms` | Sorgente dell'export (usato dai test di importazione `TddImportConfig`). |
| `import_progetto` | Progetto di destinazione dell'import di test. |
| `progetto_default` | Progetto usato quando il token non è valorizzato. |
| `progetti_api` | Mappa nome progetto -> token (e `pid`). |
| `progetti_protetti` | Progetti che non ricevono i ruoli utente copiati. |

La lettura avviene in `YamlConfig` (`mi.istitutotumori.e_crf.utils`):
- `getString(key)` per le chiavi scalari;
- `getStringList(key)` per le liste (lista vuota se la chiave manca o non è una lista).

Il file viene letto da `user.dir/file_di_servizio/config.yml` a ogni chiamata.

### 4.4 Esempio di whitelist

```yaml
config_from_survey:
  - tipo_studio
  - codice_int
  - versione_protocollo
  - data_protocollo
  - protocollo
  - dimensioni_studio
  - lingua
  - consenso
  - gender
  - year_birth
  - idbac
  - ethnicity
  - race
```

Attenzione: i nomi della whitelist devono essere **nella forma normalizzata** (singolo underscore), perché il filtro è applicato dopo la normalizzazione.

---

## 5. Instrument di laboratorio (`configlabdata`)

Per confronto, il TAB Laboratorio costruisce:

| Tipo factory | Classe | Nome (in base alla lingua) | Condizione |
|---|---|---|---|
| `lab` | `LabInstrument` | `dati_laboratorio` / `laboratory_data` | sempre |
| `configlabdata` | `ConfLabDataInstrument` | `configurazione_dati_laboratorio` / `configuration_of_lab_data` | solo se `esami_non_int == "1"` |

La lingua è letta dal campo `lingua` del record (`"2"` = italiano). `ConfLabDataInstrument` usa `WorkingLists` (dati di laboratorio, con costruzione SQL per min/max/unità). Entrambi gli instrument saltano il field `record_id`.

Questi instrument **non** dipendono da `config.yml` né dalla whitelist di `config_from_survey`.

---

## 6. Verifica e regressione

Verifiche consigliate per ciascun processo:

1. **Destinazione senza `form_1`**: dopo `accoda` o `UPDATE`, il progetto deve contenere `Record ID` in testa e nessun `record_id` duplicato.
2. **Destinazione con `record_id` già presente in altri instrument**: il riepilogo deve elencare la rimozione in "DOPPIONI ELIMINATI".
3. **UPDATE di un progetto in produzione**: gli instrument svuotati non devono comparire nel metadata inviato.
4. **TAB Standard**: nessuna variazione di output rispetto alla versione precedente (la logica è identica, solo spostata).
5. **Configurazione**: con `config_from_survey` vuota la lista include tutti i campi; con la whitelist valorizzata include solo i campi indicati; i nomi oltre 26 caratteri compaiono in "VARIABILI ELIMINATE".

---

## 7. File coinvolti

| File | Modifica |
|---|---|
| `app/service/BaseRunnerService.java` | Aggiunti `RECORD_ID`, `doppioniRimossi`, `isRecordIdInstrument`, `garantisciRecordIdUnico`. |
| `app/service/StandardRunnerService.java` | Rimosse le copie locali; usa la logica della base. |
| `app/service/LabRunnerService.java` | `garantisciRecordIdUnico` sui due processi; riga "DOPPIONI ELIMINATI" nel riepilogo. |
| `app/controller/LabController.java` | Nessuna modifica. |
| `e_crf/InstrumentFactory.java`, `ConfigurationSurveyInstrument.java`, `ConfLabDataInstrument.java` | Solo lettura (documentazione). |
| `e_crf/utils/YamlConfig.java` | Solo lettura (documentazione). |
| `file_di_servizio/config.yml` | Solo lettura (documentazione). |

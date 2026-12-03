# Sintesi: validazione Branching Logic (e_crf)

Accorpa: `chat.md`, `REFACTORING_HISTORY.md`, `REFACTORING_HISTORY_2.md`, `REFACTORING_REPORT.md`
(le parti sul caricamento di `non_blocking_vars` e sul layer API) più l'analisi di `BranchingLogicValidator`.

## 1. Cosa c'è tra parentesi quadre

| Tipo | Esempio | Chi lo valida |
|---|---|---|
| Field | `[data_nascita]` | REDCap: deve esistere in colonna A (`field_name`) |
| Checkbox | `[pgsga_symptoms(3)]` | REDCap: toglie `(n)` e verifica `pgsga_symptoms` in colonna A |
| Event / arm | `[fup_arm_1][peso]` | Non è un field; REDCap non lo cerca in colonna A |
| Smart variable | `[event-name]`, `[user-name]` | Non è un field; REDCap la riconosce da sé |

## 2. Come funziona la nostra validazione (`BranchingLogicValidator.validate`)

1. Estrae ogni `[...]` con regex.
2. Se il token è in `non_blocking_vars` (json/csv) → **ignorato** (la BL viene mantenuta).
3. Altrimenti, se non è tra i `field_name` dell'intero progetto → la BL è **bloccante**: viene svuotata e copiata in `field_annotation`.
4. Il set viene ricaricato a ogni RUN. Fallback hard-coded: `event-name`.

Conseguenza: la lista `non_blocking_vars` è un **"lascia passare"** lato nostro. Non dice nulla a REDCap.
REDCap ricontrolla tutto all'import del metadata.

## 3. Cosa è realmente bloccante per REDCap

Dall'errore:

```
if_yes_specify_the_date (L130, L132, L205, L211)
death_date_d3b616 (L211)
```

- Sono **field** (non smart variable, non evento) assenti dalla colonna A.
- Erano nel CSV, quindi il nostro validatore li ha lasciati passare, ma REDCap li ha rifiutati.
- Sono quindi entrati nel CSV "per sbaglio": **non vanno mai messi lì**.
- Se un field manca davvero, la BL deve finire in annotation (comportamento di default quando NON è in lista).

Regola: sono bloccanti per REDCap tutti i token che sono *field reali mancanti*.
Non sono bloccanti: smart variables, event/arm, checkbox il cui field base esiste.

## 4. Perché gli altri token passano

- **Smart variables** (`event-name`, `user-name`, `record-name`, ...): REDCap le riconosce sempre, in qualsiasi progetto.
- **Event / arm** (`fup_arm_1`, `c1_arm_1`, ...): non sono field, quindi non sono cercati in colonna A. In un progetto nuovo
  gli eventi ancora non esistono, e il controllo sulla colonna A non li considera. La loro correttezza si verifica
  solo dopo la definizione di eventi/arms (da verificare nella versione REDCap in uso).
- **Checkbox `x(n)`**: REDCap valida `x` in colonna A. Passano quando il field base esiste.
  Nostro codice invece confronta il token intero `x(3)` con i `field_name`, e non lo trova mai:
  per questo i `pgsga_*(n)` e `gs_q1(1)` sono stati messi nel CSV come workaround.
- Il fatto che un *field* sia presente nel `field_name` non entra in gioco con la lista: se esiste, passa comunque
  senza essere in lista.

Ipotesi dell'utente: corretta sui field (esistono → accettati), sulle smart variables (sempre valide) e sugli
event/arm (non sono validati contro la colonna A, in particolare in un progetto nuovo).

## 5. Rischi e raccomandazioni

1. **Pulire il CSV**: rimuovere `if_yes_specify_the_date`, `death_date_d3b616` e `adl_performed` (field reali; se mancano, la BL va in annotation).
2. **Checkbox**: normalizzare nel codice (`name(code)` → `name`) prima del confronto, e togliere dal CSV i `*(n)`.
   Così si evitano falsi "accettati" quando il field base non esiste.
3. **Smart variables**: riconoscerle da pattern/lista fissa nel codice (non nel CSV configurabile).
4. **Event / arm**: gestire `[evento][campo]` verificando che il token evento sia nel pattern `*_arm_N`
   (o nella lista eventi del progetto) invece di elencarli nel CSV.
5. Il CSV dovrebbe contenere solo ciò che non è né field né checkbox: ovvero eventuali eccezioni rare.
6. Il parser CSV separa anche sugli spazi: un nome con spazi verrebbe spezzato.
7. `non_blocking_vars` e `config.yml` vivono in `file_di_servizio/`; ricercati con `user.dir` → `file_di_servizio` → root → hard-coded.

## 6. Riferimenti API (da REFACTORING_REPORT)

- Il layer `ApiService` ora controlla status HTTP e `{"error": ...}`; l'errore sopra proviene dall'import metadata.
- `setMetadata` invalida la cache; il token non è più loggato; l'endpoint è configurabile in `config.yml` (`redcap_api_url`).

# Guida al file di configurazione `config.yml`

Data: 25.11.2026
Percorso: `file_di_servizio/config.yml` (nella cartella del progetto e_crf)

---

## 1. A cosa serve

Il file `config.yml` contiene le impostazioni che e_crf legge all'avvio e durante ogni operazione:

- i **progetti REDCap** e i relativi **token** di accesso API;
- l'**indirizzo** dell'API REDCap;
- il **progetto di default** usato quando non si inserisce un token;
- le **survey da nascondere** nel menu a tendina;
- i parametri per l'**export/import di test**;
- la **composizione** dell'instrument di configurazione delle survey (`config_from_survey`).

Modificando questo file non serve ricompilare il programma. Le modifiche hanno effetto alla successiva operazione. Al più basta clickare sul pulsante "Refresh" dell'app.

---

## 2. Come viene letto il file

- Il file viene letto ogni volta che serve un valore, quindi una modifica è subito attiva alla prossima operazione.
- Il percorso è costruito a partire dalla **cartella di lavoro** del programma: `<cartella di lavoro>/file_di_servizio/config.yml`.
- Il formato è **YAML**: l'indentazione conta e si usano **spazi**, non tabulazioni.
- Il simbolo `#` introduce un commento: tutto ciò che segue sulla stessa riga viene ignorato.
- I testi possono essere tra virgolette (`"..."`) o senza. Usare le virgolette è consigliato per i valori con spazi o caratteri speciali.

> **Attenzione – avvio tramite `run_e_crf_STANDALONE.bat`.** Lo script non imposta la cartella di lavoro. Se il programma viene avviato con doppio clic dalla cartella `file_di_servizio`, la cartella di lavoro può essere quella dello script e il file non viene trovato. In tal caso compare l'errore *"Errore durante la lettura del file YAML"*. Per evitarlo, avviare il programma dalla cartella principale del progetto e_crf. Questo comportamento va verificato sul proprio ambiente.

---

## 3. Riepilogo dei parametri

| Chiave | Tipo | Obbligatoria | Chi la usa |
|---|---|---|---|
| `survey_NON_attive` | lista | no | Menu survey (TAB Standard) |
| `progetti_api` | mappa | **sì** | Tutte le chiamate API |
| `progetti_protetti` | lista | no | TAB Standard (ruoli utente) |
| `progetto_default` | testo | **sì** (se si lascia il token vuoto) | TAB Standard, TAB Laboratorio |
| `record_default` | testo | no | Non letta dal codice attuale |
| `redcap_api_url` | testo | **sì** | Tutte le chiamate API |
| `export_progetto` | testo | no | Test di import (`TddImportConfig`) |
| `export_record_id` | testo | no | Test di import |
| `export_forms` | lista | no | Test di import |
| `import_progetto` | testo | no | Test di import |
| `import_config_instrument` | testo | **sì** per la modalità gruppo | TAB Standard (modalità gruppo) |
| `config_from_survey` | lista | no | TAB Standard (modalità gruppo) |

Le chiavi sono sensibili alle maiuscole: `survey_NON_attive` va scritta esattamente così.

---

## 4. Descrizione dei parametri

### 4.1 `survey_NON_attive`

Elenco dei nomi di survey da **non mostrare** nel menu a tendina del TAB Standard. Il file di esempio nasconde le survey `survey_introduzione`, `survey_randomization`, `survey_lab_data`, `survey_strumenti`, `survey_variabili`.

```yaml
survey_NON_attive:
  - survey_introduzione
  - survey_randomization
```

Variazioni:
- **Lista vuota** (`survey_NON_attive: []`): tutte le survey sono visibili.
- **Chiave assente**: come lista vuota.
- Il nome deve corrispondere esattamente al nome della survey in REDCap.

Nota: il filtro agisce solo sul menu. Non impedisce l'elaborazione di una survey se il nome viene digitato a mano.

---

### 4.2 `progetti_api`

Mappa che associa un **nome logico** di progetto al suo **token** API. Il nome logico è la chiave con cui il codice recupera il token. Ogni voce ha la forma:

```yaml
progetti_api:
  "Nome logico del progetto":
    token: "TOKEN_API_DEL_PROGETTO"
    pid: 123
```

| Sotto-chiave | Obbligatoria | Note |
|---|---|---|
| `token` | **sì** | Token API generato in REDCap per quel progetto. Se manca, il programma segnala *"Token mancante in config.yml"*. |
| `pid` | no | Identificativo numerico del progetto in REDCap. È presente come informazione: il codice attuale non la legge. |

Errori possibili:
- Nome progetto non presente nella mappa → *"Progetto API non trovato in config.yml: <nome>"*.
- Nome scritto con maiuscole/minuscole o spazi diversi → stesso errore. Il nome deve coincidere carattere per carattere.

#### Nomi logici usati dal programma

Il codice usa in modo fisso questi due nomi (costanti in `YamlConfig`):

| Costante nel codice | Nome logico atteso | Uso |
|---|---|---|
| `PROGETTO_SURVEY` | `"Survey produzione"` | Survey sorgente: export record, metadata survey |
| `PROGETTO_ECRF_TOOLS` | `"Tools produzione"` | Tools: metadata strumenti standard, ruoli utente |

Se si rinominano queste voci in `progetti_api`, il programma smette di trovare il token. Per cambiare progetto di riferimento senza rinominare, cambiare il **token** sotto il nome esistente.

#### Variazioni del token

- **Stesso token per più nomi**: è ammesso (nel file di esempio `Survey produzione` e `Survey eCRF` hanno lo stesso token). Non cambia il comportamento, ma va mantenuto coerente quando si cambia un token.
- **Token di un progetto di test**: basta sostituire il valore del token; i nomi restano invariati.
- **Aggiunta di un progetto**: aggiungere una nuova voce sotto `progetti_api`, con la stessa indentazione.

Esempio di aggiunta:

```yaml
progetti_api:
  # ... voci esistenti ...
  "Nuovo progetto di prova":
    token: "0123456789ABCDEF0123456789ABCDEF"
    pid: 500
```

> **Sicurezza.** I token sono credenziali: chi legge il file può usare il progetto REDCap. Non condividere il file e non inserirlo in repository pubblici.

---

### 4.3 `progetti_protetti`

Elenco dei **nomi logici** di progetti che **non devono ricevere** i ruoli utente copiati dai tool standard. Il programma ricava il token di ciascun nome e lo confronta con il progetto di destinazione.

```yaml
progetti_protetti:
  - "Survey eCRF"
  - "eCRF tools"
  - "eCRF demo"
```

Comportamento:
- Se il progetto di destinazione ha un token presente in questo elenco, la copia dei ruoli utente **non viene eseguita**.
- Ogni nome elencato deve esistere in `progetti_api`; altrimenti compare l'errore *"Progetto API non trovato"*.
- Il programma aggiunge sempre la stringa vuota alla lista dei token protetti. Quindi un progetto senza token non riceve i ruoli.

---

### 4.4 `progetto_default`

Nome logico del progetto da usare quando **il campo token nell'interfaccia è vuoto**.

```yaml
progetto_default: "testGian_1"
```

- Il valore deve essere presente in `progetti_api`.
- Usato dal TAB Standard e dal TAB Laboratorio.
- Se il campo non è impostato e il valore manca, l'operazione fallisce con errore sul token.

---

### 4.5 `record_default`

```yaml
record_default: "default"
```

Parametro presente nel file ma **non letto dal codice attuale**. Può essere mantenuto come riferimento; modificarlo non produce effetti.

---

### 4.6 `redcap_api_url`

Indirizzo dell'endpoint REDCap API. Tutte le chiamate API lo usano.

```yaml
redcap_api_url: "https://redcap.example.edu/api/"
```

Regole:
- Deve terminare con `/api/`.
- È consigliato **HTTPS**. Il file di esempio usa HTTP: va verificato con l'amministratore di rete.
- Se la chiave manca, la chiamata API fallisce.
- Cambiare questo valore cambia il server di destinazione di **tutte** le operazioni.

---

### 4.7 Parametri di export/import di test

Usati dai test di importazione (`TddImportConfig`). Non influenzano l'uso normale del programma.

| Chiave | Significato | Esempio |
|---|---|---|
| `export_progetto` | Nome logico del progetto sorgente da cui esportare il record | `"Survey eCRF"` |
| `export_record_id` | Record da esportare | `"1_TEST_gian"` |
| `export_forms` | Lista delle instrument da esportare | `- survey_introduzione` |
| `import_progetto` | Nome logico del progetto di destinazione dell'import | `"testGian_1"` |

```yaml
export_progetto: "Survey eCRF"
export_record_id: "1_TEST_gian"
export_forms:
  - survey_introduzione
  - survey_registration
  - survey_consenso
import_progetto: "testGian_1"
```

Variazioni:
- Per cambiare il record di test basta cambiare `export_record_id`.
- Se `export_forms` è vuota, il test non esporta alcuna instrument.

---

### 4.8 `import_config_instrument`

Nome (Form Name) dell'instrument di configurazione creato dal TAB Standard in **modalità gruppo**.

```yaml
import_config_instrument: "config_from_survey"
```

Regole:
- **Obbligatorio** per la modalità gruppo. Se manca o è vuoto, il programma segnala *"Chiave mancante in config.yml: import_config_instrument"*.
- REDCap accetta solo nomi in minuscolo: usare solo lettere minuscole, numeri e underscore.
- Il nome viene usato anche per cercare la whitelist (vedi 4.9): la lista deve avere **la stessa chiave** di questo valore.

Variazione: per cambiare il nome, cambiare il valore **e** rinominare la chiave della lista in 4.9.

---

### 4.9 `config_from_survey` (whitelist dell'instrument di configurazione)

Lista dei nomi di variabile da includere nell'instrument di configurazione. La chiave deve avere **lo stesso nome** del valore di `import_config_instrument`.

```yaml
config_from_survey:
  - tipo_studio
  - codice_int
  - lingua
  - consenso
```

Regole di funzionamento:

| Situazione | Risultato |
|---|---|
| Lista presente con nomi | Nell'instrument entrano solo le variabili elencate, se estratte dalla survey. |
| Lista vuota (`config_from_survey: []`) | Entrano **tutte** le variabili estratte dalla survey (comprese quelle di configurazione come **complete...** che bisognerà poi, eventualmente, ripulire). |
| Chiave assente | Come lista vuota. |
| Nome nella lista non estratto dalla survey | Viene ignorato, senza errore. |
| Nome con triplo underscore (`campo___opzione`) | Non trova corrispondenza: scrivere il nome **normalizzato** (`campo_opzione`). |
| Variabile con nome più lungo di 26 caratteri | Viene eliminata e segnalata nel riepilogo come "VARIABILI ELIMINATE". |

Le variabili escluse automaticamente, anche se presenti nella lista, sono:
- `record_id`;
- le variabili dell'instrument `survey_lab_data`.

---

## 5. Esempio completo commentato

```yaml
# ----- Survey da nascondere nel menu -----
survey_NON_attive:
  - survey_introduzione
  - survey_lab_data

# ----- Progetti e token -----
progetti_api:
  "Survey produzione":          # nome logico usato dal codice: NON rinominare
    token: "TOKEN_SURVEY"
  "Tools produzione":          # nome logico usato dal codice: NON rinominare
    token: "TOKEN_TOOLS"
  "Progetto di prova":
    token: "TOKEN_PROVA"
    pid: 461

# ----- Progetti protetti (nessuna copia di ruoli utente) -----
progetti_protetti:
  - "Progetto di prova"

# ----- Default quando il token è vuoto -----
progetto_default: "Progetto di prova"

# ----- Endpoint API -----
redcap_api_url: "https://redcap.example.edu/api/"

# ----- Test di import -----
export_progetto: "Progetto di prova"
export_record_id: "1"
export_forms:
  - survey_introduzione
import_progetto: "Progetto di prova"

# ----- Instrument di configurazione (modalità gruppo) -----
import_config_instrument: "config_from_survey"
config_from_survey:
  - tipo_studio
  - lingua
```

---

## 6. Errori più frequenti

| Messaggio | Causa | Soluzione |
|---|---|---|
| *Errore durante la lettura del file YAML* | File non trovato o sintassi YAML errata | Verificare il percorso (sezione 2) e l'indentazione (spazi, non tab). |
| *Progetto API non trovato in config.yml: X* | Il nome logico non esiste in `progetti_api` | Confrontare il nome con quello in `progetti_api`, carattere per carattere. |
| *Token mancante in config.yml per il progetto: X* | Voce senza `token` | Aggiungere la riga `token:` sotto il nome del progetto. |
| *Chiave mancante in config.yml: import_config_instrument* | Modalità gruppo senza chiave | Aggiungere `import_config_instrument`. |
| Variabili non presenti nell'instrument di configurazione | Whitelist con nomi errati o con triplo underscore | Usare i nomi normalizzati e verificare l'ortografia. |
| Menu survey incompleto | Nome in `survey_NON_attive` non corrispondente | Usare il nome esatto della survey in REDCap. |

---

## 7. Buone pratiche

1. **Fare una copia** del file prima di ogni modifica.
2. **Modificare una voce alla volta** e verificare l'operazione.
3. **Non cambiare i nomi logici** `Survey produzione` e `Tools produzione` senza aggiornare il codice.
4. **Tenere coerenti** `import_config_instrument` e la chiave della whitelist.
5. **Proteggere i token**: limitare l'accesso al file e non copiarlo in ambienti non controllati.
6. **Usare il file di esempio** come modello, sostituendo solo i valori necessari.

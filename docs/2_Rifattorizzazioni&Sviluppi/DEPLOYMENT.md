# Guida di Build e Deployment

> Documento unico di riferimento per build, deployment e gestione a runtime dei
> file di configurazione dell'applicazione **e_crf**. Sostituisce i precedenti
> `DEPLOYMENT.md` e `SOLUTION_SUMMARY.md` (contenuti qui unificati e deduplicati).
> Per lo storico della rifattorizzazione che ha introdotto questo meccanismo vedi
> [`REFACTORING_UNIFIED.md`](./REFACTORING_UNIFIED.md); per gli scenari di test
> vedi [`TEST_SCENARIOS.md`](./TEST_SCENARIOS.md).

## 1. Struttura del progetto

I file di configurazione "non bloccanti" sono tenuti **fuori dal JAR**, in una
cartella esterna `file_di_servizio/`, per poter essere modificati senza dover
ricompilare l'applicazione:

```
e_crf/
├── pom.xml                       # Configurazione Maven
├── src/
│   ├── main/
│   │   ├── java/                 # Codice sorgente
│   │   └── resources/            # Risorse applicative (NO configurazione di deployment)
│   └── test/java/                # Test unitari
├── file_di_servizio/             # Cartella di configurazione ESTERNA al JAR
│   ├── non_blocking_vars.json    # Variabili non-bloccanti (formato JSON)
│   ├── non_blocking_vars.csv     # Variabili non-bloccanti (formato CSV)
│   └── README_DEPLOYMENT.md      # Dettagli sul formato dei file
└── target/                       # Output di build
    ├── e_crf-2.0.1.jar           # JAR eseguibile
    └── file_di_servizio/         # Copia dei file di configurazione
```

## 2. Build

```powershell
cd .\e_crf\
mvn clean package
```

Questa operazione:
1. Compila il codice Java.
2. Copia le risorse in `target/classes/`.
3. Copia la cartella `file_di_servizio/` in `target/file_di_servizio/`.
4. Crea il JAR eseguibile `target/e_crf-<version>.jar`.

Varianti utili:

```powershell
# Build senza eseguire i test (più veloce)
mvn clean package -DskipTests

# Solo test
mvn test

# Solo i test del validatore di branching logic
mvn test -Dtest=BranchingLogicValidatorTest
```

## 3. Deployment in produzione

### Struttura di deployment consigliata

```
/opt/app/e_crf/
├── e_crf-<version>.jar
├── file_di_servizio/
│   ├── config.yml
│   ├── non_blocking_vars.csv
│   └── run_e_crf_STANDALONE.bat
├── docs/
│   ├── 1_documentazioneProgettoIniziale/
│   ├── 2_Rifattorizzazioni&Sviluppi/
│   └── presentations/
└── site/   (contiene le ApiDocs)
    └── apidocs/index.html
```

### Passi di deployment

1. **Copiare il JAR**
   ```bash
   cp target/e_crf-1.1.2.jar /opt/app/e_crf/
   ```

2. **Copiare la cartella file_di_servizio**
   ```bash
   cp -r target/file_di_servizio /opt/app/e_crf/
   ```

3. **Lanciare l'applicazione**
   ```bash
   cd /opt/app/e_crf
   java -jar e_crf-1.1.2.jar
   ```



## 4. Caricamento a runtime dei file di configurazione

`BranchingLogicValidator` cerca il set di variabili "non bloccanti" nel seguente
ordine di priorità, fermandosi al primo file trovato e non vuoto:

| Ordine | Percorso | Note |
|---|---|---|
| 1 | `./file_di_servizio/non_blocking_vars.json` | **Prioritario**, struttura consigliata |
| 2 | `./file_di_servizio/non_blocking_vars.csv`  | **Prioritario** |
| 3 | `./non_blocking_vars.json` | Root della working directory (retrocompatibilità) |
| 4 | `./non_blocking_vars.csv`  | Root della working directory (retrocompatibilità) |
| 5 | *(nessun file trovato)* | Fallback hard-coded: `Set.of("event-name")` |

> ⚠️ I file vengono letti **una sola volta**, al caricamento della classe
> `BranchingLogicValidator`: eventuali modifiche a runtime richiedono il riavvio
> dell'applicazione.

Scenari supportati, tutti verificati dai test automatici (vedi
[`TEST_SCENARIOS.md`](./TEST_SCENARIOS.md)):

| Scenario | Struttura | Risultato |
|---|---|---|
| Produzione (consigliato) | JAR + `file_di_servizio/` nella working directory | ✅ |
| Produzione (retrocompatibile) | JAR + file nella root (senza cartella) | ✅ |
| Eclipse | Progetto con `file_di_servizio/` nella root | ✅ (automatico) |
| Nessun file di configurazione | Solo JAR | ✅ (usa il fallback) |

### Formato dei file

- **JSON** - array di stringhe: `["event-name", "survey-complete", "your-new-var"]`
- **CSV** - valori separati da virgola: `event-name,survey-complete,your-new-var`

Dettagli completi del formato in
[`file_di_servizio/README_DEPLOYMENT.md`](../file_di_servizio/README_DEPLOYMENT.md).

## 5. Sviluppo locale / Eclipse

Durante lo sviluppo i file si trovano in `file_di_servizio/` (sorgente) e, dopo
il build, anche in `target/file_di_servizio/`.

Quando si avvia l'app da Eclipse, la working directory è di norma la **root del
progetto**, dove `file_di_servizio/` è già presente: nessuna configurazione
aggiuntiva è necessaria. Se si modificano i file:
1. Fare un refresh (F5) del progetto in Eclipse.
2. Riavviare l'applicazione per ricaricare i file.

Per impostare esplicitamente la working directory: **Run → Run Configurations →
Arguments → Working directory**.

## 6. Troubleshooting

| Problema | Soluzione |
|---|---|
| "File non trovato" in esecuzione | Verificare che `file_di_servizio/` sia presente nella working directory da cui si lancia il JAR. |
| Variabili non caricate correttamente | Verificare il formato JSON/CSV (vedi sezione 4) e controllare nei log il messaggio `Loaded NON_BLOCKING vars from <path>`. |
| In Eclipse i file non vengono trovati | Verificare la working directory nelle Run Configurations e fare un refresh (F5) del progetto. |

## 7. Note storiche

- **v2.1.X e successive**: numerazione corrente del progetto.
- **Rifattorizzazione caricamento configurazione** (introdotta in v1.1.2): spostamento
  dei file di configurazione da `src/main/resources` alla cartella esterna
  `file_di_servizio/`, con caricamento dinamico a runtime e priorità
  `file_di_servizio/` > root > fallback hard-coded. Dettagli completi in
  [`REFACTORING_UNIFIED.md`](./REFACTORING_UNIFIED.md).

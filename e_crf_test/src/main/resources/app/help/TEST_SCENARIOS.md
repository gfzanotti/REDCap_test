# Test di Verificazione - Caricamento Configurazione

Questo documento contiene i comandi per verificare che il caricamento dei file di configurazione funziona correttamente in tutti gli scenari.

## Scenario 1: Caricamento da `file_di_servizio/` (Scenari - CONSIGLIATO)

### Test in Produzione (Windows)

```powershell
# 1. Crea una directory di test
mkdir C:\test_deployment
cd C:\test_deployment

# 2. Copia il JAR
cp C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\target\e_crf-1.1.2.jar .

# 3. Copia la cartella file_di_servizio
cp -r C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\target\file_di_servizio .

# 4. Struttura attesa:
# C:\test_deployment\
# ├── e_crf-1.1.2.jar
# └── file_di_servizio\
#     ├── non_blocking_vars.json
#     ├── non_blocking_vars.csv
#     └── README_DEPLOYMENT.md

# 5. Esegui l'app (i file dovrebbero essere trovati in file_di_servizio/)
java -jar e_crf-1.1.2.jar

# ATTESO: Nei log dovrai vedere:
# "Loaded NON_BLOCKING vars from C:\test_deployment\file_di_servizio\non_blocking_vars.json"
# o
# "Loaded NON_BLOCKING vars from C:\test_deployment\file_di_servizio\non_blocking_vars.csv"
```

### Test in Produzione (Linux/Mac)

```bash
# 1. Crea una directory di test
mkdir ~/test_deployment
cd ~/test_deployment

# 2. Copia il JAR
cp ~/e_crf/target/e_crf-1.1.2.jar .

# 3. Copia la cartella file_di_servizio
cp -r ~/e_crf/target/file_di_servizio .

# 4. Esegui l'app
java -jar e_crf-1.1.2.jar

# ATTESO: Nei log vedrai:
# "Loaded NON_BLOCKING vars from /home/user/test_deployment/file_di_servizio/non_blocking_vars.json"
```

## Scenario 2: Caricamento da Root (Retrocompatibilità)

### Test con file nella root

```powershell
# 1. Crea directory di test
mkdir C:\test_root
cd C:\test_root

# 2. Copia JAR
cp C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\target\e_crf-1.1.2.jar .

# 3. Copia file DIRETTAMENTE nella root (NON in file_di_servizio)
cp C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\file_di_servizio\non_blocking_vars.json .
# oppure
cp C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\file_di_servizio\non_blocking_vars.csv .

# 4. Struttura:
# C:\test_root\
# ├── e_crf-1.1.2.jar
# ├── non_blocking_vars.json
# └── non_blocking_vars.csv

# 5. Esegui l'app (i file dovrebbero essere trovati nella root)
java -jar e_crf-1.1.2.jar

# ATTESO: Nei log vedrai:
# "Loaded NON_BLOCKING vars from C:\test_root\non_blocking_vars.json"
```

## Scenario 3: Test in Eclipse

### Verifica che file_di_servizio esista nel progetto

```powershell
# Verificare la struttura del progetto
ls -Recurse C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\file_di_servizio\

# Output atteso:
# Mode                 LastWriteTime         Length Name
# ----                 ---------         ------  ----
# -a---- 14/09/2026 15:30             33 non_blocking_vars.json
# -a---- 14/09/2026 15:30            140 non_blocking_vars.csv
# -a---- 14/09/2026 15:30           2295 README_DEPLOYMENT.md
```

### Lanciare da Eclipse

1. Aprire Eclipse
2. Clic destro sul progetto `e_crf`
3. **Run As** → **Run Configurations**
4. Selezionare la configurazione Java principale (o crearla)
5. Tab **Arguments**
6. Verificare **Working directory**: deve essere il root del progetto (di default è OK)
7. Click **Run**

**Atteso nei console log di Eclipse:**
```
Loaded NON_BLOCKING vars from <PROJECT_PATH>\file_di_servizio\non_blocking_vars.json
```

Se non vedi questo messaggio:
- Verifica che `file_di_servizio/` esista nella root del progetto
- Fai un refresh (F5) del progetto in Eclipse
- Riavvia l'app

## Scenario 4: Priorità (file_di_servizio > root)

Questo test verifica che i file in `file_di_servizio/` hanno priorità sulla root.

```powershell
# 1. Crea directory di test
mkdir C:\test_priority
cd C:\test_priority

# 2. Copia JAR
cp C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\target\e_crf-1.1.2.jar .

# 3. Copia file nella root
echo '["root-var"]' | Out-File -Encoding UTF8 non_blocking_vars.json

# 4. Copia file in file_di_servizio
mkdir file_di_servizio
echo '["servizio-var"]' | Out-File -Encoding UTF8 file_di_servizio\non_blocking_vars.json

# 5. Struttura:
# C:\test_priority\
# ├── e_crf-1.1.2.jar
# ├── non_blocking_vars.json (contiene ["root-var"])
# └── file_di_servizio\
#     └── non_blocking_vars.json (contiene ["servizio-var"])

# 6. Esegui l'app
java -jar e_crf-1.1.2.jar

# ATTESO: Nei log vedrai:
# "Loaded NON_BLOCKING vars from C:\test_priority\file_di_servizio\non_blocking_vars.json"
# (file_di_servizio ha PRIORITA')
```

## Scenario 5: Fallback (nessun file trovato)

```powershell
# 1. Crea directory di test vuota
mkdir C:\test_empty
cd C:\test_empty

# 2. Copia solo JAR (NO file di configurazione)
cp C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf\target\e_crf-1.1.2.jar .

# 3. Struttura:
# C:\test_empty\
# └── e_crf-1.1.2.jar

# 4. Esegui l'app
java -jar e_crf-1.1.2.jar

# ATTESO: Nei log vedrai:
# "Using default NON_BLOCKING vars (fallback)"
# L'app userà: Set.of("event-name")
```

## Test Unitari Automatici

Per verificare che la logica di caricamento funziona correttamente, esegui i test:

```powershell
cd C:\_DATI\_WorkSpaces\j2ee_2025\REDCap\codice\e_crf

# Esegui solo i test di BranchingLogicValidator
mvn test -Dtest=BranchingLogicValidatorTest

# Output atteso:
# Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
# BUILD SUCCESS
```

I test verificano:
- ✅ `testParseJsonInMemory` - Parsing JSON generico
- ✅ `testParseCsvInMemory` - Parsing CSV generico
- ✅ `testLoadFromFileServizioDirJson` - Caricamento da file_di_servizio (JSON)
- ✅ `testLoadFromFileServizioDir` - Caricamento da file_di_servizio (CSV)
- ✅ `testFileServizioJsonHasPriority` - Priorità file_di_servizio (JSON)
- ✅ `testFileServizioCsvHasPriority` - Priorità file_di_servizio (CSV)
- ✅ `testFallbackToRootWhenFileServizioEmpty` - Fallback a root
- ✅ `testFallbackWhenNoFilesAvailable` - Fallback hard-coded

## Verifica nei Log

Durante l'esecuzione, cerca questi messaggi nel log:

| Messaggio | Significato |
|-----------|-------------|
| `Loaded NON_BLOCKING vars from <PATH>` | File trovato e caricato con successo |
| `Using default NON_BLOCKING vars (fallback)` | Nessun file trovato, usa hard-coded |
| `Errore leggendo file <PATH>: <ERROR>` | File trovato ma errore di lettura |

## Troubleshooting

### File non trovato

1. **Verifica percorso working directory:**
   ```powershell
   # Stampa la working directory attuale
   $pwd
   ```

2. **Verifica che i file esistono:**
   ```powershell
   # Controlla file_di_servizio
   ls file_di_servizio\
   
   # Controlla root
   ls *.json, *.csv
   ```

3. **Nei log di Eclipse:**
   - Vai a Window → Show View → Console
   - Guarda il messaggio di caricamento

### Priorità non corretta

- Verifica che `file_di_servizio/` contenga effettivamente il file
- Il file in `file_di_servizio/` ha sempre priorità sulla root

### In Eclipse: "File not found"

- Verificare che `file_di_servizio/` sia nella root del progetto
- Fare un refresh (F5) del progetto
- Controllare le Run Configurations → Working directory

## Conclusione

Se tutti gli scenari funzionano come descritto, la rifattorizzazione è completa e corretta! ✅

# appunti/annotazioni prevalentemente di implementazione e processo
![Badge](https://img.shields.io/badge/Gian-rev_0.0-red)

## 1. ***Differenze estrazioni vs API***
**metadata (API)** (LAB) ottengo Json con tutti i 18 campi, come estrazione "manuale" del *Data Dictionary*
<pre>          a me interessano field_name: "wbc_01" e descrizione "Field Label":"Wbc"</pre>
**record (API)**   sono i valori delle survey compilate (in questo caso) es LAB => Json [{"wbc_01":"0", "platelets_022:"1", ...}]

---


## 2. ***Problemi***

* redcap NON è MODULARE, è **"GRANITICO"** (riferito a scarico / ma soprattutto carico dizionari). WORKAROUND?
<pre>          per cui bisogna "preparare tutto il pacchetto"</pre>
* lo scarico del "Data Dictionary" in formato .csv e la medesima operazione sul "metadata" hanno **chiavi codificate diversamente!!!** WORKAROUND?
* comportamento scarico/ricarico Instrument MedicalHistory??
<pre>          problema con il formato/tipo??</pre>
* INSTRUMENT LABORATORIO "troppo confuso", non si vedono gli errori/problemi -> devo scomporlo
	* separare le query ma poi come passo i parametri variabili
	* separare HTML ma poi come passo i parametri variabili

* SISTEMA DI LOGGING **importante per GCP**

----

## 3. ***Miglioramenti futuri*** ![Badge](https://img.shields.io/badge/Gian-non_prioritaria-red)
* REQUISITO suddividere la tabella laboratorio in più sotto tabelle: con quale logica? e i nomi delle variabili dei "field"; si tratta di andare a parcellizzare un ciclo su più punti ma come conrollo gli item che entrano dentro il ciclo -> foorse la soluzione mifgliore è fare prima un ordinamento delle variabili di laboratorio e nei cicli fare test su _01, _02, ... 

* Prevedere la creazione dello strumento "configuration of lab data" e richiamo nelle dynamic query dei campi dello strumento in base alla risposta positiva alla domanda "E' previsto che il paziente possa arrivare in INT con esami fatti altrove?" presente nella survey 

* strumento Monitor: il campo "crf_instrument" è formato dai nomi degli strumenti presenti una eCRF quindi la richiesta sarebbe quella di popolarlo con gli strumenti che l'API andrà a scrivere in quello specifico progetto

## 4. ***DECISIONI***
* **codifica sottoinsiemi esami** POSIZIONALE -> gli ultimi 3 caratteri sono _XY, un token e 2 cifre (permettono 100 sottoinsiemi) 
* se il PI nella **survey - Introduzione** sceglie

  *  <u>Trial interventistico no profit</u>  (prima scelta di 4)
   * Studio osservazionale prospettico no profit
   * Studio osservazionale retrospettivo no profit
   * Studio osservazionale prospettico e retrospettivo no profit
   * Studio osservazionale prospettico no profit
(in questa survey è il campo più significativo forse l'unico) bisogna creare un oggetto con circa 6 INSTRUMENTS, quelli descritti nel documento *PRO-G-14-DSC*
bisogna considertare gli instrument che sono presenti sia in standard che default (standard AND default)
  
  * MEDICAL HISTRORY
  * RECIST / iRECIST / mRECIST CRITERIA (NO)
  * ADVERSE EVENTS e SAE (2 instruments !)
  * CONCOMITANT MEDICATION
  * MONITOR
  * ACKNOWLEDGMENT (NO)
  * oltre al CLINICAL LABORATORY DATA
  
Questi instruments vanno creati con i modelli base (template) presenti nel progetto **eCRF Tools**

## 5. ***TEST***  (tester = utente finale)

#### STRUMENTI DA UTILIZZARE
* App (GUI) REDCap
* REDCap client web (per la verifica del funzionamento delle APIe la validazione degli import)
* Notepad++ per verificare la memorizzazione dei file .csv con la giusta struttura
* connessione VPN

#### ATTIVITA' INIZIALI COMUNI
  * Lo sviluppatore fornisce una versione del file eseguibile. 
  * Il tester crea un nuovo progetto in REDCap e abilita l'utenza "etl_dwh" nel caso necessiti l'accesso al progetto con i permessi di utilizzo delle API. 
  * Il tester richiede per l'utente "etl_dwh" il token delle API. L'amministratore di REDCap accetta la richiesta e l'utente "etl_dwh" lo visualizza.


* ##### test nuovo rilascio file .jar e utilizzo del tab "STANDARD" con uso delle API
  * Il tester avvia l'applicazione fornita dallo sviluppatore e clicca sulla tab "STANDARD"
  * Il tester copia il token visualizzato in REDCap nell'interfaccia, compila il campo con il numero del record della survey da utilizzare, indica che **non va creato** lo strumento del laboratorio e decide di far girare l'applicativo utilizzando il metodo di scrittura con le API
  * Il tester attende che l'interfaccia restituisca il messaggio che ha finito l'attività e controlla che nell'ultima riga venga riportato il numero di righe scritte in REDCap
  * Il tester controlla che in REDCap siano stati creati tutti gli strumenti previsti dalla tab "STANDARD"


* ##### test nuovo rilascio file .jar e utilizzo del tab "STANDARD" con file CSV
  * Il tester avvia l'applicazione fornita dallo sviluppatore e clicca sulla tab "STANDARD"
  * se il tester non inserisce alcun parametro ed esegue (clicca sul tasto) "***Run***" viene visualizzato un messaggio che ricorda di inserire il *Record Id* (mandatorio per determinare il tipo di Trial)

  * Il tester compila il campo con il numero del record della survey da utilizzare, sceglie dalla seconda "combo" se vuol costruire un nuovo progetto o accodare i dati a un progetto già esistente (in questo caso è mandatorio il TOKEN), e decide di far girare l'applicativo utilizzando il metodo di creazione del file CSV (scelta della prima "combo").
  * Il tester attende che l'interfaccia restituisca il messaggio che ha finito l'attività e controlla che il file CSV sia stato generato correttamente.
  * Il tester carica il file CSV in "Data Dictionary".
  * Il tester controlla che in REDCap siano stati creati tutti gli strumenti previsti dalla tab "STANDARD"
  
* ##### test nuovo rilascio file .jar e utilizzo del tab "LAB" con file CSV
  * Il tester avvia l'applicazione fornita dallo sviluppatore e clicca sulla tab "LAB" (selezionato di default)
  * se il tester non inserisce alcun parametro ed esegue (clicca sul tasto) "***Run***" (quindi senza parametri) viene memorizzato solo il file .csv
  * se il tester esegue il "***Run***" scegliendo come output (scelta combo) "*importa dati con API*" non avendo inserito altri campi -> importa i dati nel progetto "Nuova CRF Base (bozza)"; cancella il pregresso e memorizza il laboratorio scelto (se non c'è scelta viene preso il Record 1 del progetto "Survey eCRF")
  * Il tester  esegue il "***Run***" impostando: 
    - Token
	- survey = "survey_lab_data"
	- RecordId = "3"
	- output = API
	nel progetto Nuova CRF Bozza 2 cancella il pregresso e inserisce "Laboratory Data" con 243 fileds
	
	
<pre>
tipo di ERRORE
ERRORE INTERNO IMPREVISTO: 
	Cannot invoke "java.utils.list.add(Object)" because "...e_crf.AbstractInstrument.fields" is null
*
*
*
*
*
*
*
</pre>
	
	
	


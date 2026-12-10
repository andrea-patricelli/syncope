# Flusso standard Browser → Codex → Review

Versione: 1.2 — 8 dicembre 2026\
Ambito: riferimento operativo trasversale ai progetti.  
Scopo: verificare e riprendere il processo anche da una chat nuova, senza dipendere dalla memoria delle conversazioni.

Questo documento consolida il processo concordato. Non attesta lo stato attuale di alcun repository, non approva funzionalità e non autorizza operazioni Git o esterne. Le convenzioni specifiche dei prodotti e i comandi di test devono essere ricavati dal progetto verificato.

## 1. Uso rapido

1. Apri la chat del progetto, oppure una chat nuova.
2. Allega questo documento, gli AGENTS.md applicabili, il Project Context e il round corrente, se esiste.
3. Fornisci il repository e il branch/commit esatto, oppure un'esportazione aggiornata del progetto. Per lavoro non committato, fornisci anche il diff e i file nuovi.
4. Incolla il prompt di verifica della sezione 12.
5. Esamina il rapporto di allineamento. Se occorre una migrazione, la chat prepara un round documentale e il relativo prompt per Codex.
6. Dopo l'esecuzione locale, porta il risultato al browser per la review indipendente.

Un URL GitHub non rende visibili modifiche locali, file ignorati o l'AGENTS.md globale del computer. Questi elementi vanno forniti separatamente. Una ricerca senza risultati non prova che un documento sia assente.

## 2. Ruoli e responsabilità

| Attore | Responsabilità |
| --- | --- |
| Utente / product owner | Definisce obiettivi e priorità, approva scope e decisioni materiali, esegue o approva il collaudo previsto, autorizza le operazioni Git o esterne. |
| Chat browser — pianificazione | Analizza le fonti e il codice, svolge il brainstorming, propone decisioni motivate, consolida il piano e produce documenti di round e prompt per Codex. |
| Codex — implementazione | Esegue il round approvato, risolve i dettagli ordinari entro lo scope, verifica, semplifica, aggiorna le Completion notes e restituisce evidenze. |
| Chat browser — review indipendente | Ispeziona il change set reale rispetto al round, valuta correttezza e semplicità e restituisce finding e un prompt correttivo delimitato per Codex. |

L'approvazione può già risultare dalla conversazione: non va richiesta di nuovo. Codex procede senza conferme intermedie quando requisiti, vincoli e autorizzazione sono sufficienti.

La review è indipendente dall'autovalutazione dell'implementatore: non deve assumere corretti il riepilogo o le Completion notes. Può avvenire nella chat di progetto o in una chat dedicata, purché disponga degli stessi input autorevoli e del codice effettivo.

## 3. Documenti minimi e responsabilità

| Documento | Funzione | Regola di manutenzione |
| --- | --- | --- |
| `~/.codex/AGENTS.md` | Regole generali personali di sviluppo, scope, sicurezza, verifiche e semplicità. | Si mantiene centralmente. Va fornito al reviewer se non accessibile. |
| `AGENTS.md` nel repository o nei suoi sottoambiti | Regole specifiche del progetto e differenze motivate rispetto alle convenzioni generali. | Necessario quando servono istruzioni locali; evitare duplicazioni integrali del globale. |
| `.codex-context/PROJECT_CONTEXT.md` | Baseline durevole: scopo, architettura, invarianti, tecnologie, confini, fonti e verifiche. | Codex lo modifica soltanto se il round lo prevede esplicitamente. |
| `.codex-context/rounds/RNN-titolo.md` | Piano completo di una singola attività approvata. | Durante l'implementazione Codex aggiorna soltanto `Completion notes`, salvo autorizzazione esplicita ad altre sezioni. |
| Documentazione tecnica, runbook, wiki | Dettagli architetturali, contratti, configurazione e procedure. | Restano nelle sedi esistenti; il contesto li richiama senza copiarli integralmente. |
| Roadmap o backlog, se presenti | Priorità e lavoro futuro proposto. | Una voce non costituisce automaticamente autorizzazione a implementarla. |

Il nome convenzionale è `AGENTS.md`. Non occorre creare una skill per adottare questo flusso. Skill e cataloghi Syncope/CAS sono estensioni eventuali, non prerequisiti universali.

La documentazione storica conserva le decisioni e le evidenze del momento. Deve essere chiaro quali sue regole siano ancora vigenti e quale documento mantenga oggi lo stato operativo.

### Fonti e conflitti

- Le istruzioni esplicite e le decisioni approvate dell'utente definiscono l'incarico, entro i vincoli dell'ambiente.
- Gli AGENTS.md applicabili definiscono come lavorare; le istruzioni locali pertinenti possono specializzare quelle generali. Non si presume che un file locale annulli integralmente il globale.
- Il Project Context definisce la baseline; il round definisce il cambiamento approvato rispetto a quella baseline.
- I documenti richiamati mantengono i dettagli dei contratti e delle verifiche.
- Codice e configurazioni provano ciò che è implementato, non ciò che è stato approvato o ciò che è corretto.
- I report provano soltanto le verifiche riferite a quella specifica revisione e a quell'ambiente.

Un conflitto materiale non si risolve scegliendo silenziosamente il file più recente. Va descritto con le fonti coinvolte e la decisione necessaria. Una differenza esplicitamente approvata dal round non è, da sola, un conflitto.

## 4. Contenuto del Project Context

- Scopo del prodotto e non-obiettivi.
- Repository, branch di riferimento e revisione/data dell'ultima ricostruzione.
- Tecnologie e versioni verificate, distinguendo baseline supportata, sperimentale e storica.
- Moduli, responsabilità, sistemi esterni e fonti autorevoli dei dati.
- Invarianti funzionali, di sicurezza, persistenza e compatibilità.
- Decisioni durevoli con riferimento alla fonte.
- Comandi di verifica e prerequisiti, oppure riferimenti precisi al runbook che li mantiene.
- Regole operative specifiche: Git, ambienti, gestione dei documenti e delle evidenze.
- Stato sintetico utile a riprendere il lavoro e questioni aperte realmente rilevanti.

Il contesto deve restare compatto: niente cronologia integrale dei round, log, credenziali o ripetizioni della wiki. Il backlog dettagliato resta separato quando già esiste. Non serve una lunghezza arbitraria: ogni sezione deve aiutare una decisione futura.

## 5. Contenuto minimo di un round

Un round pronto per Codex comprende:

1. Identificativo, stato, obiettivo e motivazione.
2. Baseline di partenza, branch richiesto se vincolante, dipendenze e documenti autorevoli.
3. Requisiti verificabili e decisioni già approvate.
4. Scope e non-goal; file o aree consentite, con elenco chiuso solo quando serve realmente.
5. Vincoli di architettura, compatibilità, sicurezza e dati.
6. Piano di implementazione sufficiente a evitare nuove decisioni materiali, lasciando a Codex i dettagli ordinari.
7. Complexity budget concreto.
8. Criteri di accettazione e verifiche con comandi, prerequisiti ed esito atteso.
9. Distinzione tra verifiche obbligatorie, facoltative e condizionate all'ambiente; comportamento previsto se non eseguibili.
10. Eventuale collaudo umano e condizioni di chiusura.
11. Stop condition, autorizzazioni operative e documentazione aggiornabile.
12. Sezione `Completion notes` inizialmente vuota o marcata come non eseguita.

Il complexity budget esplicita cosa giustifica nuova complessità: per esempio nessuna nuova dipendenza runtime, nessun nuovo modulo o framework, riuso di un extension point esistente, helper solo per responsabilità riconoscibili. Eventuali nuovi tipi o configurazioni necessari devono essere motivati. Non è un obiettivo di riduzione delle righe a scapito della chiarezza.

La mappa dei round futuri può essere sintetica. Si dettaglia il prossimo round quando le sue dipendenze e le decisioni necessarie sono consolidate.

## 6. Ciclo operativo

### A. Brainstorming nel browser

La chat acquisisce obiettivo, baseline e vincoli; legge le fonti e il codice pertinente; separa fatti, proposte e incertezze; propone la soluzione più semplice adeguata e la suddivisione in round. Il product owner risolve le sole decisioni materiali ancora aperte.

La pianificazione identifica il **primo risultato minimo osservabile**, il percorso più diretto per ottenerlo con ciò che già esiste e i soli prerequisiti indispensabili. Non anticipa infrastrutture generalizzate per una verifica occasionale senza un beneficio concreto.

Quando il round estende o integra un prodotto o framework esistente, la pianificazione esamina le implementazioni e i test nativi pertinenti alla versione effettivamente utilizzata. Individua gli extension point e le convenzioni riutilizzabili prima di definire la soluzione; riporta nel round i riferimenti upstream verificati e le motivazioni degli scostamenti materiali quando incidono sulle decisioni approvate.

La pianificazione definisce i casi d’uso reali interessati e le prove necessarie, distinguendo la copertura di integrazione dagli unit test e dai gate ambientali. Chiarisce prima dell’implementazione le incertezze materiali sullo scenario o sul risultato atteso.

Output: round concreto e prompt di esecuzione pronto da passare a Codex. La chat non delega a Codex la definizione ex novo della specifica.

### B. Implementazione in Codex

Prima delle modifiche, Codex legge le istruzioni applicabili, il contesto e il round, controlla branch, HEAD e working tree e identifica modifiche preesistenti. Conferma la comprensione in non più di cinque punti, quindi procede se non vi sono blocchi.

Implementa il minimo cambiamento coerente e completo. Test, helper e dettagli ordinari strettamente necessari sono consentiti entro scope e budget: non occorre che ogni riga o metodo sia stato anticipato nel piano. Nuove funzionalità, dipendenze non approvate e refactoring adiacenti restano fuori scope.

La working tree pulita è la condizione preferita all'avvio. Una modifica preesistente estranea e preservabile non impone automaticamente uno stop. Una sovrapposizione materiale o un'origine ambigua richiede invece chiarimento.

### C. Verifiche e self-review

Codex esegue le verifiche richieste e rivede il diff completo attribuibile al round. Corregge difetti e complessità ingiustificata entro scope, quindi riesegue le verifiche interessate dalle ultime modifiche. Non usa un retry ripetuto come prova di successo: i risultati intermittenti vanno dichiarati e analizzati.

Il quality gate obbligatorio previsto dagli AGENTS.md applicabili fa parte dell’implementazione: Codex identifica i controlli configurati prima di modificare i sorgenti, li rispetta ed esegue le verifiche pertinenti prima dell’handoff, corregge le violazioni introdotte e riesegue i controlli interessati. Riporta comandi e risultati `PASS`, `FAIL` o `NOT RUN`; una compilazione riuscita non sostituisce un controllo non eseguito. Valgono le stop condition esistenti.

Un errore deve essere classificato come introdotto dal round, preesistente o ambientale, con evidenza. Non si amplia lo scope per ottenere una build verde e non si sostituisce un test reale obbligatorio con mock o ispezione statica senza autorizzazione.

### C.1 Verifiche di sviluppo e gate di qualificazione

Le verifiche necessarie a implementare correttamente il round e a diagnosticare
le modifiche introdotte sono responsabilità di Codex.

Le suite ampie o costose che servono principalmente come gate finale di
qualificazione possono essere assegnate esplicitamente all'utente quando non
sono necessarie a Codex per sviluppare o correggere il change set.

In tal caso il round distingue:

- **Developer verification**: test mirati e regressioni direttamente necessarie
  durante l'implementazione; Codex le esegue prima dell'handoff.
- **User qualification gate**: suite ampie, acceptance o verifiche finali che
  l'utente esegue dopo l'implementazione e prima della review indipendente o dell'approvazione finale, secondo il workflow del progetto.

Codex non dichiara superato un user qualification gate che non ha eseguito:
lo riporta come `PENDING USER VERIFICATION`.

Un gate assegnato all'utente non sostituisce un test che Codex necessita per
dimostrare la correttezza della modifica durante lo sviluppo. Una verifica
obbligatoria di sviluppo non eseguibile resta `NOT RUN` e comporta le stop
condition previste; non può essere trasferita all'utente implicitamente.

La responsabilità di eseguire un test è distinta dall'autorizzazione a gestire
il ciclo di vita dell'ambiente: si applicano le regole di `Verification
ownership` dell'AGENTS.md globale. L'approvazione del round o del test non
autorizza implicitamente avvio, riconfigurazione o arresto degli ambienti.

Se un user qualification gate fallisce, il relativo output diventa evidenza
per un successivo corrective pass delimitato.

### D. Review indipendente nel browser

Si forniscono contesto, round, istruzioni applicabili, change set preciso, codice risultante e risultati delle verifiche. Il browser controlla prima la coerenza degli input: un round per una propagation action non può autorizzare la review di un job non pertinente. Verifica anche le evidenze del quality gate e la copertura comportamentale richiesta secondo gli AGENTS.md applicabili.

**Confronto con le implementazioni e i test nativi**

Quando il round estende o integra un prodotto o framework esistente, la review esamina in modo indipendente il codice e i test nativi pertinenti alla versione effettivamente utilizzata. Identifica la versione risolta dalle dipendenze e usa riferimenti upstream verificabili; non presume equivalenza tra release, branch o commit differenti.

Confronta i percorsi equivalenti, le API, gli extension point, le registrazioni, le configurazioni e le infrastrutture di test quando pertinenti. Verifica il riuso dei pattern nativi che soddisfano il requisito e valuta gli scostamenti materiali, indicando il riferimento verificato, la motivazione tecnica o contrattuale e l'eventuale alternativa nativa più semplice. Un esito `PASS` non giustifica da solo uno scostamento evitabile; una differenza necessaria per il contratto approvato, la sicurezza o un vincolo concreto non è di per sé un finding.

Se le fonti native pertinenti non sono accessibili o non sono riconducibili alla versione utilizzata, dichiara il limite come non verificabile senza presumere conformità. Il confronto è parte della review esistente: non introduce nuovi gate, documenti o infrastrutture di test. Valgono le stop condition già previste per le incertezze materiali.

La review valuta anche **necessità e proporzionalità**, prima di accettare i soli esiti tecnici: confronta il risultato realmente dimostrato con classi, harness, configurazioni, controlli, tempo e passaggi operativi introdotti; cerca alternative già disponibili e impedimenti prodotti dalla soluzione stessa. Può contestare una soluzione con test e qualità `PASS` se sproporzionata, indicando costo evitabile e alternativa concreta. Non elimina controlli indispensabili né apre un nuovo gate formale.

La review è in sola lettura. Produce finding motivati e un prompt correttivo per Codex. Se mancano evidenze, può produrre un prompt di sola raccolta/diagnosi. Se non emergono finding materiali, lo dichiara e indica i limiti della verifica; non inventa correzioni per fornire comunque lavoro a Codex.

### E. Correzione, collaudo e chiusura

Codex applica le correzioni delimitate; il browser verifica il diff aggiornato e le evidenze. Il collaudo umano previsto resta distinto dai test automatici. Commit, push, merge e pubblicazione avvengono soltanto su autorizzazione specifica, che può essere già stata data nella sessione.

Non si avvia automaticamente il round successivo. La chiusura tecnica, l'accettazione del product owner e la pubblicazione sono stati distinti.

## 7. Qualità e semplicità

### Implementazione

- Preferire soluzioni presenti nel progetto e nelle versioni compatibili del prodotto di riferimento, dopo averne verificato pertinenza e contratto.
- Evitare generalizzazioni speculative, livelli intermedi senza responsabilità e configurazioni per casi non richiesti.
- Una piccola duplicazione può essere più leggibile di un'astrazione che unisce comportamenti diversi.
- Una funzione usata una volta può essere utile se esprime una responsabilità o chiarisce il flusso; il numero di utilizzi non decide da solo.
- Aggiungere controlli difensivi per input esterni, confini di fiducia e invarianti reali; evitare di mascherare errori interni con fallback silenziosi.
- Mantenere separati codice, risorse, configurazioni e dipendenze produttive da quanto serve esclusivamente alle verifiche. Applicare le regole degli AGENTS.md pertinenti per i test e i moduli FIT, senza introdurre comportamenti produttivi soltanto per agevolare i test.
- Per le modifiche alla build e alle dipendenze, rispettare la gestione centralizzata e le convenzioni del progetto, secondo gli AGENTS.md applicabili.
- Testare comportamenti, contratti e fallimenti credibili; scegliere il livello di verifica in base al rischio, riusare i test esistenti e verificare il caso d'uso reale quando serve integrazione. Applicare le regole di qualità, leggibilità, isolamento e attendibilità dei test degli AGENTS.md applicabili; non indebolire le verifiche obbligatorie.

### Leggibilità

- Usare nomi espliciti, metodi coesi e un flusso leggibile dall'alto verso il basso.
- Nei nuovi tipi, preferire costanti/campi, costruttori, metodi pubblici o entry point, quindi helper nell'ordine del flusso.
- Collocare i tipi annidati privati di supporto di norma alla fine; i tipi pubblici che fanno parte del contratto possono stare vicino all'API pertinente. Classi anonime/locali restano vicino all'uso.
- Rispettare formatter, linguaggio e convenzioni obbligatorie del progetto. Non riordinare interi file estranei al round per una preferenza estetica.
- Scrivere commenti per motivazioni, vincoli e decisioni non ovvie, evitando la parafrasi del codice. Nei test rendere comprensibili scenario e comportamento atteso.

### Passaggio finale di semplicità

Sul diff del round verificare: generalizzazioni speculative, astrazioni senza beneficio, indirezioni, controlli difensivi ingiustificati, fallback silenziosi, configurazione superflua, commenti ridondanti, letture e stati duplicati, tipi generici non necessari, test ridondanti o accoppiati all'implementazione, contaminazione dei source set o degli artefatti distribuiti di produzione da parte di codice, risorse o configurazioni esclusivamente di test, oppure del runtime produttivo da parte di dipendenze esclusivamente di test, modifiche ai POM non conformi alle regole di gestione delle dipendenze applicabili e refactoring estranei.

Semplificare senza indebolire requisiti, compatibilità documentata, sicurezza, invarianti e copertura comportamentale. Eliminare test ridondanti è possibile se la copertura necessaria resta dimostrata; non si deve conservarne artificialmente il numero.

La review del browser deve cercare attivamente opportunità concrete di semplificazione. Ogni proposta indica il codice coinvolto, il costo evitabile, l'alternativa più semplice e ciò che ne prova l'equivalenza. Una preferenza stilistica non è un bug; un intervento architetturale oltre lo scope va segnalato e può diventare una proposta di round distinto quando concretamente giustificato.

## 8. Stop condition e autorizzazioni

Codex si ferma quando incontra un conflitto materiale, una decisione funzionale/architetturale mancante, una modifica necessaria fuori scope, una tecnologia non approvata, un branch incompatibile con quello richiesto o una sovrapposizione locale non gestibile.

Si ferma anche quando un criterio obbligatorio non può essere soddisfatto nei termini del round. Una verifica dichiarata condizionata o facoltativa può essere non eseguibile senza bloccare, purché si documentino causa e limite e non si dichiari superata.

I blocchi vanno individuati prima delle modifiche quando possibile. Se emergono durante il lavoro, si preserva quanto fatto e si descrivono stato e decisione necessaria.

Per impostazione predefinita dei prompt di esecuzione: niente creazione/cambio branch o worktree, commit, amend, rebase, reset, cherry-pick, push, PR, issue, merge, release, deploy o messaggi esterni senza autorizzazione specifica. Le ispezioni Git e le consultazioni esterne pertinenti in sola lettura sono consentite. Test con scritture sono ammessi negli ambienti di prova autorizzati dal round; non si avviano prove distruttive su ambienti condivisi o produzione implicitamente.

Non esporre segreti nei prompt, log, report, diff di review o Completion notes. Usare configurazioni redatte e dati sintetici nelle evidenze.

## 9. Completion notes e pacchetto di review

Le Completion notes riportano fatti, non un'autocertificazione di approvazione:

- Baseline e ambito realmente modificato; modifiche preesistenti riconosciute.
- Requisiti implementati e file coinvolti.
- Comandi effettivamente eseguiti, ambiente e risultati essenziali.
- Verifiche automatiche superate, operative superate, fallite e non eseguibili, con cause.
- Esito della self-review e semplificazioni effettuate.
- Complexity accounting: nuovi tipi/dipendenze/configurazioni rispetto al budget, con motivazione.
- Rischi residui, finding fuori scope, blocchi o collaudi pendenti.
- Stato Git finale e operazioni autorizzate eventualmente eseguite.

Il pacchetto per il browser include:

1. Questo standard o la versione di riferimento.
2. AGENTS.md globale e locali pertinenti.
3. Project Context e round completo con Completion notes.
4. Base SHA e revisione finale; per worktree non committata, diff delle modifiche staged e unstaged e contenuto dei file nuovi.
5. Codice e test risultanti, più le dipendenze locali necessarie a interpretarli.
6. Output di verifica nuovo riferito alla revisione in review, redatto e identificabile.

Un elenco di file non identifica da solo il change set. Un archivio deve dichiarare branch, HEAD, stato locale e cosa include; non deve contenere credenziali o runtime sensibili. `git diff` da solo non comprende i file untracked.

Ogni finding del browser deve avere identificativo stabile, severità, file/posizione, requisito o costo di manutenzione coinvolto, scenario concreto, correzione minima e verifica necessaria. Separare blocchi, semplificazioni entro scope, rischi non bloccanti e osservazioni fuori scope.

## 10. Git e documenti locali

Non esiste una regola universale che imponga di committare i round. La politica va dichiarata nel progetto e resa compatibile con il passaggio al browser.

Una configurazione adottata è mantenere AGENTS.md e Project Context versionati, ignorando soltanto:

```gitignore
/.codex-context/rounds/
```

È possibile concordare una gestione diversa, anche locale per l'intero contesto. Non applicarla automaticamente agli altri progetti e non alterare `.gitignore` durante una verifica in sola lettura.

Un file già tracciato non smette di esserlo quando si aggiunge una regola ignore. La sua eventuale rimozione dall'indice è un'operazione separata da concordare. Una working tree apparentemente pulita non prova che i round ignorati siano aggiornati o disponibili al reviewer.

Per documenti ignorati conservare una copia recuperabile e fornirli esplicitamente nelle nuove chat. Non dedurre il loro contenuto da GitHub. Non confondere l'autorizzazione a implementare con quella a committare o pubblicare.

## 11. Checklist di allineamento per progetto

Compilare ogni riga con `OK`, `PARZIALE`, `MANCANTE`, `NON VERIFICABILE` o `NON APPLICABILE`, citando evidenze. Non usare una percentuale per nascondere un blocco materiale.

| ID | Controllo | Esito | Evidenza / azione minima |
| --- | --- | --- | --- |
| C01 | Repository, branch, SHA e stato locale sono identificati. | | |
| C02 | Le istruzioni globali applicabili sono note e disponibili alla review. | | |
| C03 | Le regole locali necessarie sono presenti, coerenti e senza duplicazioni contraddittorie. | | |
| C04 | Esiste un Project Context aggiornato, compatto e distinto dalla roadmap. | | |
| C05 | Baseline tecnologica, responsabilità e invarianti hanno fonti verificabili. | | |
| C06 | Documentazione corrente e storica hanno autorità chiaramente delimitata. | | |
| C07 | Il prossimo lavoro ha scope approvato; le proposte future restano separate. | | |
| C08 | Il round corrente è identificabile e completo secondo la sezione 5, oppure è dichiarato che non ce n'è uno attivo. | | |
| C09 | Il prompt Codex impone controllo iniziale, preservazione e avanzamento senza conferme superflue. | | |
| C10 | Complexity budget, self-review e semplicità sono espliciti. | | |
| C11 | Strategia dei test, quality gate applicabili, comandi, ambienti, criteri di accettazione e gestione delle verifiche non eseguibili sono chiari. | | |
| C12 | Completion notes ed evidenze distinguono esecuzione, approvazione e pubblicazione. | | |
| C13 | La review browser riceve round corretto, change set esatto e codice effettivo. | | |
| C14 | La review verifica correttezza, evidenze di qualità e copertura, aderenza motivata ai pattern nativi pertinenti e semplicità; produce un prompt Codex delimitato quando occorre. | | |
| C15 | Stop condition, segreti e autorizzazioni Git/esterne sono espliciti. | | |
| C16 | La politica Git dei documenti è dichiarata e i file ignorati sono recuperabili. | | |
| C17 | La ripresa da chat nuova è possibile con gli input disponibili. | | |

Giudizio complessivo:

- **ALLINEATO**: il processo è praticabile e verificabile; nessuna carenza materiale.
- **PARZIALMENTE ALLINEATO**: esiste il processo ma servono integrazioni delimitate.
- **NON ALLINEATO**: mancano elementi fondamentali per pianificare, eseguire o revisionare.
- **NON VERIFICABILE**: input insufficienti per un giudizio attendibile.

Lo stato del prodotto si riporta separatamente: test verdi/falliti/non eseguiti, collaudi pendenti e rischi tecnici. Essere allineato al processo non significa avere un prodotto qualificato o pronto alla pubblicazione.

### Scheda riutilizzabile

```markdown
# Verifica allineamento — <progetto>
- Data:
- Standard: WORKFLOW_STANDARD_BROWSER_CODEX.md v1.2
- Repository / branch / SHA:
- Stato locale: verificato / dichiarato dall'utente / non disponibile
- Input ricevuti e input mancanti:
- Giudizio sul processo:
- Stato tecnico del prodotto: verificato / soltanto documentato / non verificato
- Round corrente e sua fase:
- Evidenze checklist C01–C17:
- Blocchi materiali:
- Correzioni documentali minime:
- Proposte fuori scope:
- Prossima azione e responsabile:
```

## 12. Prompt per una chat nuova: verifica di allineamento

Sostituire i campi tra parentesi angolari. Se un dato manca, scrivere `non disponibile`; non inventarlo.

```text
Verifica l'allineamento del progetto al documento allegato
WORKFLOW_STANDARD_BROWSER_CODEX.md, versione 1.2.

Progetto: <nome>
Repository o archivio: <riferimento>
Branch e commit da esaminare: <branch e SHA, oppure non disponibile>
Stato locale: <stato/diff allegato, oppure non disponibile>
Round corrente: <percorso e allegato, nessuno attivo, oppure non disponibile>
AGENTS.md globale: <allegato, oppure non disponibile>
Altri input: <AGENTS.md locali, Project Context, report e documenti disponibili>

Esegui esclusivamente analisi in sola lettura. Non modificare repository,
documentazione, configurazioni o stato di ambienti; non eseguire commit,
push, merge, deploy o altre azioni esterne persistenti.

Identifica la revisione realmente accessibile. Usa le ricerche per trovare
i file, poi leggi le fonti alla revisione corretta. Non confondere un indice
di ricerca arretrato con lo stato corrente. Non dichiarare assente un file
soltanto perché non compare nella ricerca o perché è ignorato da Git.

Leggi contesto, istruzioni, round corrente e documentazione pertinente.
Confrontali con build/configurazioni e codice/test rappresentativi quando
serve a verificarne la coerenza. Non eseguire test che modificano ambienti
durante questo controllo e non attestare esecuzioni non effettuate.

Compila la checklist C01–C17 con esito ed evidenza. Distingui fatti verificati,
dichiarazioni documentali, informazioni mancanti e proposte. Valuta il
processo separatamente dalla qualità o readiness del prodotto.

Non trasformare roadmap, TODO, documenti storici o incertezze in lavoro
autorizzato. Non applicare convenzioni Syncope/CAS a progetti non pertinenti.
Non imporre il commit dei round e non modificare la politica Git esistente.

Restituisci:
1. scheda sintetica con baseline e giudizio di allineamento;
2. checklist completa e fonti;
3. carenze materiali ordinate per priorità;
4. correzioni minime necessarie e input davvero mancanti;
5. se possibile, una proposta concreta di round documentale di allineamento
   con requisiti, scope, non-goal, file, complexity budget e verifiche;
6. il prompt pronto per Codex relativo a quel round, chiaramente marcato
   come proposta da approvare prima dell'esecuzione.

Il round documentale non deve modificare codice, test, dipendenze o runtime.
Usa il prossimo identificativo disponibile: R00 solo se appropriato.
Se il progetto è già allineato, dichiaralo senza inventare un round.
Se mancano input essenziali, chiedi soltanto quelli e, quando utile,
fornisci un prompt Codex di raccolta in sola lettura.

Non divulgare segreti o dati personali presenti nelle fonti.
```

## 13. Prompt standard di esecuzione Codex

Da usare dopo l'approvazione e la disponibilità del documento di round.

```text
Implementa il round approvato:
<percorso relativo del round>

Usa come contesto stabile:
.codex-context/PROJECT_CONTEXT.md

Segui tutte le istruzioni globali e locali applicabili negli AGENTS.md.
Leggi integralmente contesto e round, i riferimenti necessari e il codice
pertinente. Controlla branch, HEAD, working tree e modifiche preesistenti.

Conferma la comprensione in non più di cinque punti: obiettivo, scope,
non-goal, vincoli principali e blocchi. Se non ci sono conflitti materiali
o altre stop condition applicabili, procedi senza attendere conferma.

Implementa il minimo cambiamento coerente e completo entro requisiti e
complexity budget. Preserva le modifiche preesistenti estranee al round.
Cerca prima il risultato minimo verificabile con strumenti e test esistenti,
rispettando i prerequisiti di sicurezza e correttezza indispensabili.
Se l'approccio incontra blocchi tecnici ripetuti, rivalutalo prima di
aggiungere ulteriori meccanismi o infrastrutture.
Quando il round estende o integra un prodotto o framework, verifica e riusa
le implementazioni, gli extension point e i test nativi pertinenti alla
versione effettivamente utilizzata, secondo gli AGENTS.md applicabili.
Prima di modificare i sorgenti, identifica i controlli di qualità applicabili.
Rispetta le relative regole durante l’implementazione ed esegui i controlli
sul risultato prima dell’handoff.
Verifica il caso d’uso reale quando serve integrazione; mantieni test leggibili,
ripetibili e indipendenti. Chiarisci prima di implementare gli scenari
materialmente incerti.
Esegui le verifiche richieste, compresi i controlli di qualità applicabili,
la self-review e il passaggio di semplicità sul diff del round. Correggi
soltanto finding entro scope e riesegui le verifiche interessate dopo le
ultime modifiche. Rispetta la responsabilità delle verifiche e le
autorizzazioni specifiche per gli ambienti.

Aggiorna soltanto Completion notes nel documento del round. Modifica
Project Context o altri documenti solo quando esplicitamente previsto.
Riporta modifiche, comandi, risultati, complexity accounting, rischi,
verifiche pendenti e osservazioni fuori scope. Mostra lo stato Git finale
e distingui le modifiche preesistenti.

Non creare o cambiare branch/worktree. Non effettuare commit, amend,
rebase, reset, cherry-pick, push, operazioni su PR/issue, release o deploy,
salvo autorizzazione specifica già fornita per questa attività.
Non divulgare segreti. Fermati dopo verifiche e resoconto finale.
```

## 14. Prompt standard di review browser

```text
Esegui una review indipendente del round approvato allegato.

Standard: WORKFLOW_STANDARD_BROWSER_CODEX.md v1.2
Project Context: <documento>
Round: <documento completo>
Istruzioni: <AGENTS.md applicabili>
Change set: <base SHA e head SHA, oppure patch e stato worktree>
Codice risultante e file nuovi: <repository/archivio/allegati>
Evidenze di verifica: <report allegati>

Controlla prima coerenza di round, contesto, revisione e change set.
Ispeziona codice e test effettivi: Completion notes e riepilogo non sono
prove sufficienti. Non revisionare modifiche preesistenti estranee.
Non modificare file o stato di sistemi e non effettuare azioni esterne.

Quando il round estende o integra un prodotto o framework, confronta in modo
indipendente il codice e i test del round con le implementazioni e i test
nativi pertinenti alla versione risolta dalle dipendenze. Usa riferimenti
upstream verificabili. Valuta il riuso dei pattern, degli extension point,
delle registrazioni e delle fixture esistenti, quando pertinenti.
Per gli scostamenti materiali non giustificati, indica il riferimento nativo,
il costo o rischio evitabile e la correzione minima. Preserva le differenze
necessarie al contratto approvato, alla sicurezza o a vincoli concreti.
Se le fonti pertinenti non sono verificabili, dichiara il limite senza
presumere conformità. Non aggiungere gate, documenti o infrastrutture.

Verifica requisiti, non-goal, correttezza, compatibilità, confini
architetturali, sicurezza e casi negativi credibili. Controlla la separazione
tra produzione e test/FIT e, quando cambiano i POM, la conformità alle regole
Maven degli AGENTS.md applicabili, senza estendere lo scope. Dove applicabili,
verifica transazioni, concorrenza, idempotenza, persistenza, restart,
recovery e contratti di protocollo. Valuta copertura, proporzionalità e
riuso dei test esistenti, precisione degli assert sugli esiti reali e
attendibilità delle evidenze. Controlla copertura dei casi d’uso reali quando
serve integrazione, leggibilità, isolamento e ripetibilità. Verifica la preferenza
per identificativi generati dall’applicazione nei test d’integrazione, la necessità
di quelli sintetici e di mock o stub. Non considerare verificata un’API mancante
sulla base di un mock del comportamento da provare.
Controlla le evidenze del quality gate applicabile (comandi, perimetro, esiti
e violazioni introdotte, eventuali bypass e verifiche non eseguite); non
confondere compilazione e controlli di qualità. Non dichiarare eseguito ciò
che non hai eseguito. Verifica letture e stati ridondanti quando pertinenti.

Prima di accettare i PASS, esegui una review della necessità e della
proporzionalità: confronta il risultato dimostrato con nuovi componenti,
harness, configurazioni, controlli, passaggi manuali e tempo impiegato.
Cerca alternative già disponibili, complessità autoreferenziale ed eventuale
perdita dell'obiettivo originale. Una soluzione funzionante ma sproporzionata
può essere respinta con evidenza del costo evitabile e una correzione minima
equivalente. Non indebolire sicurezza o verifiche necessarie, non imporre
preferenze estetiche e non introdurre nuovi gate formali.

Riporta prima i finding, ordinati per severità, ciascuno con ID, file e
posizione, requisito o costo evitabile, impatto, correzione minima e
verifica necessaria. Separa blocchi, semplificazioni entro scope, rischi
non bloccanti e osservazioni fuori scope.

Fornisci infine un unico prompt pronto per Codex limitato alle correzioni
entro scope, con finding da chiudere, invarianti da preservare, verifiche,
Completion notes e divieti Git/esterni. Se una correzione richiede nuove
decisioni o scope, proponila separatamente e non autorizzarla nel prompt.

Se il solo problema è l'assenza di evidenze, fornisci un prompt di raccolta
o diagnosi delimitato. Se non ci sono finding materiali, dichiaralo,
elenca i limiti residui e non generare lavoro correttivo artificiale.
```

## 15. Verifica periodica e manutenzione dello standard

Ripetere il controllo quando si adotta il processo, si riprende un progetto dopo una pausa, si apre una nuova chat senza contesto sufficiente, cambiano regole operative o una review evidenzia confusione tra fonti.

Per confrontare più progetti usare una tabella con: progetto, revisione verificata, esito processo, round/fase corrente, carenza principale e prossima azione. Compilarla solo dopo aver verificato ciascun progetto; non usare ricordi di chat come certificazione attuale.

Aggiornare questo standard quando cambia una regola comune approvata, incrementando la versione e annotando la modifica. Le eccezioni di un singolo progetto restano nel suo contesto o AGENTS.md. Non moltiplicare documenti e gate senza un problema concreto che li giustifichi.

### Registro versioni

- **1.2 — 2026-12-08:** recepisce il confronto con implementazioni e test nativi pertinenti durante la pianificazione, l’implementazione e la review indipendente, con riferimenti verificabili e motivazione degli scostamenti materiali, senza nuovi gate o documenti; consolida la separazione tra produzione e test/FIT e il rispetto della gestione delle dipendenze e dei plugin Maven; rafforza il riuso, la proporzionalità dei test, la copertura dei casi d’uso reali, la leggibilità, l’isolamento e la verifica degli esiti reali; rende esplicito il controllo del quality gate esistente nel ciclo operativo e nella review.
- **1.1 — 2026-11-13:** esplicita risultato minimo nella pianificazione e review indipendente della necessità e proporzionalità, senza ulteriori documenti o gate.
- **1.0 — 2026-09-07:** consolidamento del flusso browser/Codex/review, checklist riutilizzabile, prompt di ripresa, semplicità e politica non obbligatoria di versionamento dei round.

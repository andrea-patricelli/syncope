# R01 - SYNCOPE-2013: selective sequential propagation for uidOnCreate

## Status and baseline

- Stato: **Approved for implementation** (soluzione A e perimetro approvati dal product owner; test concordati). Nessuna implementazione o verifica runtime ancora attestata.
- Repository: `andrea-patricelli/syncope`, branch `SYNCOPE-2013`, base SHA `a8c11eeddfa3e7942e192248e786c09249160912`, versione `4.1.5-SNAPSHOT`.
- Issue: [SYNCOPE-2013](https://issues.apache.org/jira/browse/SYNCOPE-2013), *Attributes set as uidOnCreate are not correctly filled on concurrent multiple propagations*. Descrizione fornita dal product owner nella conversazione: più risorse senza priorità, con schemi uidOnCreate distinti, assegnate alla creazione di un utente; alcuni attributi rimangono vuoti per la concorrenza dei task. La pagina Jira non è stata acquisita direttamente.
- Documenti autorevoli: `.codex-context/PROJECT_CONTEXT.md`, `.codex-context/WORKFLOW_STANDARD_BROWSER_CODEX_V1_2.md`, `~/.codex/AGENTS.md`, `.codex-context/AGENTS.md` (posizione locale riferita da Codex), eventuali AGENTS.md applicabili. Non spostare i documenti. Il Project Context mantiene la baseline, questo round autorizza soltanto la modifica qui definita.
- Il rapporto diagnostico locale precedente indica HEAD coincidente, nessuna modifica tracciata/staged, tre documenti locali untracked in `.codex-context/`, FIT non eseguito e artefatti Maven/WAR non allineati. Sono evidenze riferite da Codex, da ricontrollare prima del lavoro.

## Objective and approved decisions

Eliminare la competizione tra le scritture uidOnCreate prodotte da più propagazioni dello stesso batch atteso, conservando il ciclo di vita nativo di ogni task. Primo risultato osservabile: il FIT esistente dimostra che tutti e tre gli UID risultano correttamente valorizzati nella risposta REST e in una lettura successiva.

| Priorità | nullPriorityAsync | Comportamento approvato |
| --- | --- | --- |
| Esplicita | Indifferente | Percorso sequenziale nativo invariato, inclusa interruzione per fallimento prioritario. |
| null | true | Percorso concorrente fire-and-forget invariato; eventuale lost update resta fuori scope. |
| null | false | Sequenzialità selettiva dei soli task candidati a valorizzare uidOnCreate; altri task concorrenti come oggi. |

La distinzione tra esecuzione concorrente dei worker e attesa sincrona del chiamante è essenziale. Il FIT usa `createUser()` senza header asincrono, quindi `nullPriorityAsync=false`. La soluzione A è approvata. B (sincronizzazione delle scritture), C (raccolta e consolidamento degli UID) e il locking transazionale sono esclusi: non riaprirli. Si accetta il costo della sequenzialità delle operazioni esterne interessate. Non si introduce alcuna promessa di concorrenza sicura tra batch indipendenti o Core diversi.

## Scope and implementation plan

Unici file Java autorizzati (elenco chiuso):

1. `core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java`.
2. `fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java` (solo `issueSYNCOPE2013()` e import strettamente necessari).

Nel metodo `PriorityPropagationTaskExecutor.execute(Collection<PropagationTaskInfo>, boolean, String)`:

- Lasciare intatto il ramo delle risorse prioritarie e il ramo `nullPriorityAsync=true`. Non cambiare priorità configurate né considerare prioritari i task selezionati.
- Nel solo ramo con attesa dei task non prioritari, individuare i candidati a valorizzare uidOnCreate attraverso il provision dell'AnyType effettivo del task (`getProvisionByAnyType(taskInfo.getAnyType())`, coerente con `doCreate()`). Un task CREATE o UPDATE con uidOnCreate configurato può arrivare a doCreate(); non classificare per la sola presenza di CREATE. Non serializzare DELETE per correggere problemi di rimozione; non coinvolgere realm/task senza provision pertinente. Non introdurre controlli remoti preventivi o inferire una creazione da connObjectKey. Usare il criterio nativo, senza cambiare la semantica di configurazione di uidOnCreate.
- Sottomettere i task ordinari al pool esistente, mantenendoli concorrenti anche rispetto alla sequenza dei candidati. Sottomettere i candidati uno per volta al medesimo pool; attendere il completamento effettivo di ciascuno prima della sottomissione del successivo. La sequenzialità è locale al batch, non globale. Non eseguire i candidati direttamente nel thread chiamante: il contesto transazionale cambierebbe. Riutilizzare `newPropagationTaskCallable`, contesto domain/executor/authorities, reporter e gestione nativa di sottomissione, rifiuto e attesa. Attendere anche i task ordinari come previsto dal contratto esistente.
- Un fallimento non prioritario (incluso un worker terminato con eccezione) non deve impedire le altre propagazioni; conservare reporting, logging, retry, azioni, eventi e tracciamento esistenti. Se `Future.get()` è interrotto, non sottomettere un altro candidato mentre il precedente potrebbe essere ancora attivo; preservare l'interruzione e non rappresentare come riusciti i task non eseguiti. Gestire tale caso localmente senza riscrivere il trattamento generale degli errori. Se non è possibile farlo entro budget e contratti nativi, fermarsi.
- Non cambiare `AbstractPropagationTaskExecutor`, `PropagationTaskInfo`, `PropagationReporter`, `DefaultAnyUtils`, DAO, API, JPA/Neo4j, eventi o confini transazionali. Non cambiare la semantica di DELETE, le propagazioni singole, il comportamento delle risorse senza uidOnCreate, o altri aspetti del provisioning. Un gruppo misto con DELETE o task/azioni che scrivono altri attributi non costituisce una garanzia generale contro lost update. Non ampliare lo scope per affrontarlo. Se la soluzione introduce un conflitto nuovo in gruppi misti/prioritari, fermarsi e documentarlo.

## FIT regression: mandatory implementation constraints

Modificare esclusivamente il metodo `UserIssuesITCase.issueSYNCOPE2013()`, mantenendo il normale stile FIT e i servizi già disponibili. Riferimenti nativi: `issueSYNCOPE1809()`, `issueSYNCOPE2006()` nello stesso file; `UserITCase.async()` per il contratto asincrono; `AbstractITCase.createUser()`, `attr()` e `getUUIDString()` quando utili. Non riscrivere gli altri test.

### Fixture and setup

- Sostituire la seconda risorsa REST duplicata con `RESOURCE_NAME_TESTDB`, mantenendo `RESOURCE_NAME_REST` e `RESOURCE_NAME_LDAP`. La copia REST punta allo stesso target e alla stessa chiave, quindi con la sequenzialità potrebbe eseguire UPDATE invece di CREATE. Le tre risorse scelte sono native e presenti nei MasterContent JPA e Neo4j; non aggiungere fixture, connettori o risorse. Non modificare i mapping salvo la configurazione temporanea uidOnCreate del provision USER; impostare tutte e tre le priorità a null tramite i servizi esistenti.
- Tre schemi plain String readonly, distinti e con nomi specifici di SYNCOPE-2013 (non riusare i nomi condivisi dai test precedenti), aggiunti a `minimal user` tramite i servizi esistenti. Usare un utente univoco con gli attributi richiesti dalle risorse e le sole tre risorse selezionate. Conservare il builder esistente o riusare un helper nativo equivalente, senza cambiarne il comportamento necessario.
- Salvare prima delle modifiche le configurazioni originali delle risorse (priorità e uidOnCreate del provision USER) e lo stato necessario a ripristinare `minimal user`. Proteggere anche il setup mutante con try/finally. Non usare il DTO mutato come copia della configurazione originaria. Non hardcodare le priorità originali.

### Assertions

- Creare l'utente con `createUser()` e comportamento nativo `nullPriorityAsync=false`. Nessuna attesa artificiale: il chiamante aspetta i worker.
- Verificare esattamente tre propagation status, uno per ciascuna risorsa attesa, tutti `ExecStatus.SUCCESS`, senza dipendere dall'ordine. Usare asserzioni semplici.
- Per ciascuna risorsa, leggere l'oggetto esterno con `RESOURCE_SERVICE.readConnObject(resourceKey, AnyTypeKind.USER.name(), userKey)` e confrontare il suo UID (`Uid.NAME`, `__UID__`) con il valore dell'attributo plain corrispondente; esigere un UID non vuoto e un solo valore nello schema. Non usare come oracolo un valore ricavato dallo stesso attributo uidOnCreate. Verificare sia il UserTO restituito dalla create sia una nuova lettura `USER_SERVICE.read(userKey)`. Se una fixture non espone l'UID come previsto o non effettua una vera create, diagnosticare e fermarsi prima di sostituirla o indebolire le asserzioni. Non imporre che i tre valori siano diversi: gli schemi sono distinti, non necessariamente i valori.
- Niente asserzioni su tempi, ordine dei task, dettagli privati dell'executor. Niente retry del test, sleep, polling o sincronizzazione artificiale.

### Cleanup

- Nel finally, eliminare l'utente di test (se creato), ripristinare i valori originali delle tre risorse mediante effettive `RESOURCE_SERVICE.update()` e rimuovere soltanto gli schemi del test da `minimal user`, persistendo l'aggiornamento; quindi cancellare gli schemi creati. Gestire setup parziale e asserzioni fallite senza lasciare modifiche alle fixture condivise; non sopprimere errori di cleanup, né mascherare il fallimento principale. Usare variabili locali e semplici controlli necessari, non un framework di cleanup. Non cancellare oggetti preesistenti. Rispettare il comportamento DELETE esistente senza cambiarlo.
- Non mantenere il catch generico che trasforma una SyncopeClientException in un fail senza aggiungere evidenza, né il finally vuoto. Lasciare emergere i fallimenti originali con diagnostica utile.

## Complexity budget

| Elemento | Limite |
| --- | --- |
| Classi di produzione modificate | 1, PriorityPropagationTaskExecutor |
| Classi di test modificate | 1, UserIssuesITCase; un solo metodo di test |
| Nuovi tipi, moduli, dipendenze, configurazioni, executor, lock, coordinatori | 0 |
| Nuovi helper generici di test, mock, fixture XML, script di connettore, hook di produzione per test | 0 |

In produzione un piccolo helper privato è ammissibile soltanto se esprime una responsabilità chiara o evita duplicazione del percorso di sottomissione esistente; nessun nuovo contratto o astrazione generalizzata. Non riformattare/riordinare il file, non modificare codice estraneo, non imporre un limite artificiale di righe. Niente CompletableFuture, latch, barrier, Thread.sleep, Awaitility nel nuovo test, harness o test a tempo. La presenza di test PASS non giustifica una soluzione sproporzionata.

## Verification and acceptance

Developer verification obbligatoria (Codex):

1. Prima di ogni modifica verificare repository, branch, HEAD, status/diff e istruzioni applicabili. Identificare un ambiente FIT locale isolato e sacrificabile con prerequisiti nativi (JDK 21, Maven >=3.9.5, servizi FIT e dipendenze, compresa risoluzione snapshot); verificare il reale allineamento tra sorgenti e artefatti utilizzati da Cargo, in particolare `PriorityPropagationTaskExecutor` e `AbstractPropagationTaskExecutor`. Il rapporto precedente segnala bytecode non allineato: non usare WAR/JAR obsoleti. Ricompilare/installare localmente quanto necessario usando il build nativo, senza nuove infrastrutture, pubblicazioni o modifiche ai POM. Non lanciare una suite completa come prima azione. Se prerequisiti obbligatori non sono soddisfatti, fermarsi prima della modifica di produzione quando possibile.
2. Modificare il solo FIT come sopra e provarlo sulla produzione invariata della baseline. Dalla root: `mvn -f fit/core-reference/pom.xml verify "-Dit.test=UserIssuesITCase#issueSYNCOPE2013"`. Verificare dai report Failsafe che il metodo sia stato realmente eseguito (non skipped). Distinguere difetto, fixture e ambiente. Una mancata riproduzione non dimostra l'assenza del difetto: dichiararla e proseguire se lo scenario e gli oracoli sono validi; nessun loop di retry per ottenere il risultato desiderato.
3. Implementare A, ricostruire gli artefatti effettivamente usati e ripetere lo stesso FIT sulla versione modificata. Deve passare con UID corretti in risposta e lettura successiva, tre SUCCESS e cleanup riuscito. Eseguire anche le regressioni native, senza modificarle: `mvn -f fit/core-reference/pom.xml verify "-Dit.test=UserIssuesITCase#issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async"`. Se necessario eseguire i tre selettori separatamente con lo stesso comando, documentando il motivo. I report devono attestare le esecuzioni effettive. Non usare test saltati o risultati vecchi come PASS.
4. Checkstyle nativo sui due moduli toccati (`mvn -f core/provisioning-java/pom.xml checkstyle:check` e `mvn -f fit/core-reference/pom.xml checkstyle:check`), `git diff --check` e `git diff --cached --check`; esaminare il diff effettivo rispetto alla base. Confrontare la modifica con i pattern nativi e fare self-review e passaggio di semplicità. Verificare nel codice, senza aggiungere harness, il trattamento di CREATE/UPDATE, fallimenti non prioritari, rifiuti, interruzione dell'attesa, conservazione del ramo prioritario/async e concorrenza dei task ordinari. Dichiarare che una review statica non sostituisce test di questi casi. Non correggere regressioni preesistenti fuori scope.

I test mirati e le regressioni sono obbligatori. Se non eseguibili o falliti, segnare il risultato reale e il blocco; non dichiarare il round verificato. Non è richiesta una suite completa o una matrice multi-backend in questo round; nessun user qualification gate aggiuntivo concordato. L'utente effettua l'accettazione finale dopo review indipendente. Eventuali verifiche ulteriori richiedono decisione esplicita, non nuovi test automatici in autonomia.

## Stop conditions and delivery

Fermarsi su divergenza materiale di baseline, istruzioni incompatibili, sovrapposizioni locali non gestibili, prerequisiti obbligatori mancanti, necessità di superare budget o di cambiare i comportamenti esclusi. Conservare il lavoro già fatto e riportare la decisione necessaria. Non inventare soluzioni B/C per superare un blocco. Preservare modifiche preesistenti, documenti e file non tracciati. Non modificare Project Context, AGENTS.md, workflow, .gitignore o altri file. Aggiornare soltanto la sezione Completion notes di questo round, oltre ai due file Java autorizzati e agli ordinari output di build/test.

Divieto assoluto di commit/push anche sul fork, e di staging, fetch/pull, modifica di ref, cambio branch/worktree, reset, merge, rebase, cherry-pick, PR/issue/commenti, release, deploy o altre scritture remote. Solo ispezioni Git e consultazioni in lettura. Le scritture di test sono autorizzate esclusivamente nell'ambiente locale di prova isolato; non usare sistemi condivisi o reali. Non divulgare segreti.

Per la review browser fornire round con Completion notes, istruzioni applicabili (incluso AGENTS globale, redatto se necessario), Project Context, base SHA/HEAD/stato locale, diff completo staged/unstaged attribuibile al round e codice risultante, contenuto di eventuali file nuovi, report Failsafe e comandi con evidenze di allineamento degli artefatti. Non committare per consegnare. La chiusura tecnica e l'accettazione del product owner sono distinte; nessun avvio automatico di altri round.

## Source references (pinned baseline)

- [PriorityPropagationTaskExecutor: callable e coordinamento](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java#L104-L239)
- [AbstractPropagationTaskExecutor: doCreate, createOrUpdate, retry e lifecycle](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/AbstractPropagationTaskExecutor.java)
- [DefaultAnyUtils: addAttr/removeAttr](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/core/persistence-common/src/main/java/org/apache/syncope/core/persistence/common/entity/DefaultAnyUtils.java#L304-L348)
- [UserIssuesITCase: test nativi e regressione](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java#L1610-L1849)
- [UserITCase.async](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserITCase.java#L881-L908)
- [AbstractITCase: createUser](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/fit/core-reference/src/test/java/org/apache/syncope/fit/AbstractITCase.java#L716-L725)
- [MasterContent JPA](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/core/persistence-jpa/src/test/resources/domains/MasterContent.xml), [MasterContent Neo4j](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/core/persistence-neo4j/src/test/resources/domains/MasterContent.xml)
- [REST SearchScript](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/fit/core-reference/src/test/resources/rest/SearchScript.groovy)
- [FIT POM](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/fit/core-reference/pom.xml), [Building Syncope](https://github.com/andrea-patricelli/syncope/blob/a8c11eeddfa3e7942e192248e786c09249160912/src/site/xdoc/building.xml)

## Completion notes

### Risultato e ambito

L’operatore ha chiesto di ripartire dal suo diff e ha escluso esplicitamente la gestione dedicata di `InterruptedException`. La versione finale mantiene le sue modifiche Java. Nel solo caso di interruzione durante `Future.get()`, il catch generico registra l’errore e il ciclo può sottomettere il candidato successivo mentre il precedente è ancora attivo. Il flag del thread può essere consumato. Questa è la deviazione dalla gestione dell’interruzione descritta nel round approvato. Le verifiche qui riportate non qualificano quel caso.

Baseline operativa `b7faa790dfd411f9473f62db71d3c93d8b5be095`, branch `SYNCOPE-2013`, repository `andrea-patricelli/syncope`. Lo SHA originario resta nella sezione approvata. Il FIT ha riprodotto il difetto sulla baseline e ha superato la stessa prova con la soluzione A.

- `PriorityPropagationTaskExecutor.java` sottomette prima i task ordinari al pool esistente. Nel solo batch senza priorità con attesa, accoda i candidati `CREATE` o `UPDATE` con `uidOnCreate` configurato sul provision dell’AnyType effettivo. Sottomette e attende un candidato alla volta sullo stesso pool. Il percorso prioritario e il contratto asincrono restano quelli nativi.
- `UserIssuesITCase.java`, import e `issueSYNCOPE2013()`. Il test usa REST, LDAP e TESTDB, ciascuna con priorità null e uno schema String readonly distinto. Richiede esattamente tre esiti `SUCCESS` per l’insieme di risorse. Legge `__UID__` attraverso `RESOURCE_SERVICE.readConnObject()` e lo confronta con l’unico valore dello schema nella risposta alla create e in `USER_SERVICE.read()`.
- Il setup salva priorità e `uidOnCreate` prima delle mutazioni. Il `finally` usa `assertAll` di JUnit per eseguire il cleanup in ordine inverso. Elimina l’utente creato, ripristina le risorse con `RESOURCE_SERVICE.update()`, rimuove da `minimal user` le sole associazioni aggiunte e cancella gli schemi dopo la rimozione. Un errore di cleanup resta visibile come errore primario o come eccezione soppressa di quello già in corso.

### Comandi, provenienza e risultati

| Verifica | Comando o evidenza | Esito |
| --- | --- | --- |
| Identità e stato iniziale | `git rev-parse --show-toplevel HEAD`, `git config --get remote.origin.url`, `git --no-optional-locks status --short --branch --untracked-files=all`, `git --no-optional-locks diff HEAD --stat` | PASS. Branch e SHA confermati, nessuna modifica tracciata iniziale. |
| Toolchain | `java -version`, `mvn -version` | PASS. Temurin 21, Maven 3.9.11. ConnId 1.6.2.0-SNAPSHOT risolto dalla cache. |
| Prima build applicativa | `mvn -o -B -ntp -pl fit/core-reference -am -Pall -DskipTests -Dmaven.build.cache.enabled=false package install:install` | FAIL ambientale iniziale. `git-commit-id-plugin-core:6.2.2` assente in cache. Il modulo provisioning ha compilato 46 sorgenti prima dell’errore nel modulo starter. |
| Build applicativa ripetuta | `mvn -B -ntp -pl fit/core-reference -am -Pall -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS. WAR FIT e artefatti installati localmente senza avviare servizi. Log `/tmp/syncope-r01-baseline-build-online.log`. |
| Checkstyle iniziale | `mvn -o -B -ntp -f core/provisioning-java/pom.xml checkstyle:check` e `mvn -o -B -ntp -f fit/core-reference/pom.xml checkstyle:check` | Provisioning PASS. FIT FAIL preesistente, unica violazione `LineLength` in `issueSYNCOPE1809()`, 125 caratteri su 120. Corrispondeva alla riga 1640 del file immutato letto con `git show`. |
| Compilazione e Checkstyle FIT dopo ritocco dell’operatore | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Pall -Dmaven.build.cache.enabled=false test-compile checkstyle:check` | PASS. Sorgente ricompilato, zero violazioni. Checkstyle Maven 3.6.0 e motore 9.3 con XML Syncope, inclusi i sorgenti di test. |
| FIT sulla baseline | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | FAIL atteso. Failsafe ha eseguito 1 test, 1 failure, 0 errori, 0 skip. `Missing syncope2013TestDbUid in create response` dopo i tre `SUCCESS` e la lettura dell’UID della risorsa. La prova si è fermata al primo assert fallito. Log `/tmp/syncope-r01-fit-baseline.log`. |
| Ricostruzione provisioning corretto | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS. Ricompilato il sorgente applicativo modificato. JAR installato nella cache Maven locale. Log `/tmp/syncope-r01-provisioning-build.log`. |
| FIT con prima versione della correzione | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | PASS. Report Failsafe letto prima della prova successiva. 1 eseguito, 0 failure, 0 errori, 0 skip. Tre esiti `SUCCESS`, tre UID corretti in risposta e lettura successiva, nessun errore di cleanup. Log `/tmp/syncope-r01-fit-patched.log`. |
| Regressioni FIT con prima versione della correzione | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | PASS. Failsafe ha eseguito `issueSYNCOPE1809`, `issueSYNCOPE2006` e `async`. 3 eseguiti, 0 failure, 0 errori, 0 skip. JAR deployato identico a quello della correzione. Cargo ha completato lo stop e le porte FIT risultano libere. Log `/tmp/syncope-r01-fit-regressions.log`. |
| Qualità provisioning con prima versione della correzione | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -Dmaven.build.cache.enabled=false checkstyle:check modernizer:modernizer apache-rat:check tools:verify-legal-files` | PASS per i quattro goal nativi. Zero violazioni Checkstyle. Log `/tmp/syncope-r01-provisioning-quality.log`. |
| Qualità FIT | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Pall -Dmaven.build.cache.enabled=false modernizer:modernizer apache-rat:check tools:verify-legal-files` e fase `verify` del FIT corretto | PASS. I tre goal diretti sono partiti e si sono conclusi senza errori, Checkstyle ha riportato zero violazioni nel `verify`. Log `/tmp/syncope-r01-fit-quality-before.log` e `/tmp/syncope-r01-fit-patched.log`. |
| FIT dopo la rimozione della gestione dedicata | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | PASS. 1 eseguito, 0 failure, 0 errori, 0 skip. Log `/tmp/syncope-r01-final-fit.log`. |
| Build e qualità provisioning sulla copia di lavoro finale | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -DskipTests -Dmaven.build.cache.enabled=false package install:install checkstyle:check modernizer:modernizer apache-rat:check tools:verify-legal-files` | PASS. JAR ricompilato e installato, zero violazioni Checkstyle e goal nativi completati. Log `/tmp/syncope-r01-delivery-build.log`. |
| Nuova qualifica FIT e regressioni | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013+issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | PASS. I quattro selettori sono stati eseguiti e superati insieme. Una successiva rinomina locale mantiene identiche le istruzioni e le firme mostrate da `javap -c -p -s`, confronto con `cmp` PASS. La ripetizione sul JAR ricompilato è PASS. I report Failsafe attestano `issueSYNCOPE2013`, `issueSYNCOPE1809`, `issueSYNCOPE2006` e `async`, 4 eseguiti, 0 failure, 0 errori, 0 skip. Checkstyle, Modernizer e RAT hanno completato il `verify` finale. Log `/tmp/syncope-r01-delivery-fit.log`. Entrambi i sorgenti hanno conservato lo stesso SHA-256 prima e dopo Maven (`sha256sum -c /tmp/syncope-r01-delivery-sources.sha256`). |
| Verifica legale FIT finale | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS. Log `/tmp/syncope-r01-handoff-fit-legal.log`. |
| Integrità del diff | `git diff --check`, `git diff --cached --check` | PASS. |

**Artefatti caricati da Cargo.** Verificati con `python3` (`zipfile`, `hashlib`) il WAR, il JAR installato e la copia sotto `webapps/syncope/WEB-INF/lib`. Prima della correzione il `git.commit.id` del JAR starter deployato corrispondeva alla baseline. Il WAR precedente del 27 novembre conteneva un diverso bytecode per `AbstractPropagationTaskExecutor`. Queste sono le impronte SHA-256 rilevate nei deployment.

| Classe | Baseline | Prima correzione | Sorgente finale dell’operatore |
| --- | --- | --- | --- |
| `PriorityPropagationTaskExecutor.class` | `96a11bda66648f950c20f7890b2a5d482b532019603c766fa2127d3478fbcffc` | `0ab28fc74317c2595d48cf453ab4373f5d83e23bb25e23903d23213f523211b4` | `98a2b956e2b6e20040bfc51752a91ec21db126ecb6295df0a57f6915ee361065` |
| `AbstractPropagationTaskExecutor.class` | `7e5b93242fbdc0259f397218d03e50f0afd148c5152db03653b2cc4671cb7304` | `7e5b93242fbdc0259f397218d03e50f0afd148c5152db03653b2cc4671cb7304` | `7e5b93242fbdc0259f397218d03e50f0afd148c5152db03653b2cc4671cb7304` |

L’operatore ha autorizzato esplicitamente avvio e arresto via Cargo per il FIT locale. Il profilo `embedded` è quello del POM. L’ultima copia in Cargo coincide byte per byte con il JAR ricompilato e con quello incorporato nel WAR. I log attestano lo stop di Cargo e le porte FIT risultano libere dopo l’esecuzione finale. Maven ha costruito i WAR con i goal nativi. `-DskipTests` era limitato al packaging dei JAR applicativi.

### Self-review, complessità e rischi residui

- Verificati nel diff il ramo prioritario, il reporting `CREATED` nel ramo asincrono, la sottomissione concorrente dei task ordinari e il loro percorso di attesa preesistente. I candidati usano il provision dello stesso AnyType di `doCreate()`, anche per `UPDATE`, con esclusione di DELETE e delle risorse prive di provision pertinente. Il filtro finale usa `StringUtils.isNotBlank()`. Il binder nativo `ResourceDataBinderImpl` salva come null una configurazione blank ricevuta via API e accetta un nome di schema solo se esiste. `doCreate()` usa `!= null`. I filtri differiscono per un valore blank già presente fuori dal normale percorso del binder, caso non esercitato dal FIT. Si riusano callable, contesto domain/executor/authorities e reporter. Le transazioni e il lifecycle del task restano nel percorso nativo.
- In caso di rifiuto si riusa `rejected()` con `NOT_ATTEMPTED`. Un’eccezione del worker viene registrata e lascia proseguire la sequenza. L’attesa dei candidati usa il catch generico richiesto dall’operatore. Nessun esito di successo aggiunto dal coordinamento per task non eseguiti. La review statica di questi percorsi non equivale a test dedicati di rifiuto, eccezione o interruzione.
- Il passaggio di semplicità ha confermato un solo helper privato, `submit()`, per evitare di duplicare l’autenticazione, la sottomissione, il reporting asincrono e il rifiuto. Nel FIT una sola associazione risorsa/schema governa setup e assert. Rimossi la risorsa REST duplicata, i ripristini con priorità hardcoded e il catch che sostituiva l’errore originale.
- Complexity accounting. Una classe di produzione e un metodo di test in una classe esistente. Zero nuovi tipi, moduli, API, dipendenze, configurazioni, executor, lock, coordinatori, migrazioni, extension point, helper di test, mock, fixture o hook.
- Resta il costo della sequenzialità delle operazioni esterne candidate. Le prove sono circoscritte al batch atteso e all’ambiente `embedded`. Batch indipendenti, modalità fire-and-forget e altri backend non sono qualificati contro lost update. Suite completa e matrice multi-backend non richieste.

### Stato Git e pacchetto di review

HEAD `b7faa790dfd411f9473f62db71d3c93d8b5be095` su `SYNCOPE-2013`. Due file Java modificati e unstaged. Nello stesso file di test l’operatore ha spezzato una riga di `issueSYNCOPE1809()`. Il ritocco di stile è estraneo al diff attribuibile al round. I quattro documenti locali in `.codex-context/` risultano untracked. Nel round è stata aggiornata solo questa sezione. Nessuno staging, commit, cambio ref o scrittura remota.

Il diff Java attribuibile al round sulla copia di lavoro finale è sotto. Include gli interventi applicativi autorizzati dall’operatore in questa ripresa. L’indice è vuoto per il round. La modifica documentale corrisponde a questa sezione.

```diff
diff --git a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
index 50efacd963..7a38d81f94 100644
--- a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
+++ b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
@@ -30,0 +31 @@ import java.util.concurrent.Future;
+import org.apache.commons.lang3.StringUtils;
@@ -31,0 +33 @@ import org.apache.syncope.common.lib.types.ExecStatus;
+import org.apache.syncope.common.lib.types.ResourceOperation;
@@ -59 +61,2 @@ import org.springframework.core.task.AsyncTaskExecutor;
- * Tasks related to resources with NULL priority are executed after other tasks, concurrently.
+ * Tasks related to resources with NULL priority run after prioritized tasks. When the caller waits, tasks that may
+ * write uidOnCreate run one at a time, while the other tasks can run concurrently.
@@ -197,0 +201 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+            // tasks related to resources with uidOnCreate will be sequentially executed
@@ -202,0 +207 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+                List<PropagationTaskInfo> uidOnCreateTasks = new ArrayList<>();
@@ -205,14 +210,10 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-                    String domain = AuthContextUtils.getDomain();
-                    Set<SyncopeGrantedAuthority> authorities = authDataAccessor.getAuthorities(executor, null);
-
-                    try {
-                        futures.add(completionService.submit(
-                                newPropagationTaskCallable(taskInfo, reporter, domain, executor, authorities)));
-
-                        if (nullPriorityAsync) {
-                            reporter.onSuccessOrNonPriorityResourceFailures(
-                                    taskInfo, ExecStatus.CREATED, null, null, null, null);
-                        }
-                    } catch (Exception e) {
-                        LOG.error("While submitting task for async execution: {}", taskInfo, e);
-                        rejected(taskInfo, e.getMessage(), reporter, executor);
+                    if (!nullPriorityAsync
+                            && (taskInfo.getOperation() == ResourceOperation.CREATE
+                            || taskInfo.getOperation() == ResourceOperation.UPDATE)
+                            && taskInfo.getResource().getProvisionByAnyType(taskInfo.getAnyType())
+                            .filter(provision -> StringUtils.isNotBlank(provision.getUidOnCreate()))
+                            .isPresent()) {
+                        uidOnCreateTasks.add(taskInfo);
+                    } else {
+                        submit(completionService, taskInfo, reporter, executor, nullPriorityAsync)
+                                .ifPresent(futures::add);
@@ -223,0 +225,13 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+                    for (PropagationTaskInfo taskInfo : uidOnCreateTasks) {
+                        Optional<Future<TaskExec<PropagationTask>>> futureOpt =
+                                submit(completionService, taskInfo, reporter, executor, false);
+                        if (futureOpt.isPresent()) {
+                            try {
+                                futureOpt.get().get();
+                            } catch (Exception e) {
+                                LOG.error("While submitting task with uid on create sequential execution: {}", taskInfo,
+                                        e);
+                            }
+                        }
+                    }
+
@@ -239,0 +254,25 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+
+    private Optional<Future<TaskExec<PropagationTask>>> submit(
+            final CompletionService<TaskExec<PropagationTask>> completionService,
+            final PropagationTaskInfo taskInfo,
+            final PropagationReporter reporter,
+            final String executor,
+            final boolean nullPriorityAsync) {
+
+        String domain = AuthContextUtils.getDomain();
+        Set<SyncopeGrantedAuthority> authorities = authDataAccessor.getAuthorities(executor, null);
+
+        try {
+            Future<TaskExec<PropagationTask>> future = completionService.submit(
+                    newPropagationTaskCallable(taskInfo, reporter, domain, executor, authorities));
+            if (nullPriorityAsync) {
+                reporter.onSuccessOrNonPriorityResourceFailures(
+                        taskInfo, ExecStatus.CREATED, null, null, null, null);
+            }
+            return Optional.of(future);
+        } catch (Exception e) {
+            LOG.error("While submitting task for async execution: {}", taskInfo, e);
+            rejected(taskInfo, e.getMessage(), reporter, executor);
+            return Optional.empty();
+        }
+    }
diff --git a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
index 8165d42a00..87d6df4b9d 100644
--- a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
+++ b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
@@ -21,0 +22 @@ import static org.awaitility.Awaitility.await;
+import static org.junit.jupiter.api.Assertions.assertAll;
@@ -39,0 +41 @@ import java.nio.charset.StandardCharsets;
+import java.util.ArrayList;
@@ -41,0 +44 @@ import java.util.Collection;
+import java.util.HashMap;
@@ -42,0 +46 @@ import java.util.List;
+import java.util.Map;
@@ -45,0 +50 @@ import java.util.concurrent.TimeUnit;
+import java.util.stream.Collectors;
@@ -118,0 +124 @@ import org.identityconnectors.framework.common.objects.OperationalAttributes;
+import org.identityconnectors.framework.common.objects.Uid;
@@ -120,0 +127 @@ import org.junit.jupiter.api.Test;
+import org.junit.jupiter.api.function.Executable;
@@ -1769,33 +1776,17 @@ public class UserIssuesITCase extends AbstractITCase {
-        // 1. add two new schemas externalKey and anotherExternalKey and update provision accordingly
-        PlainSchemaTO externalKeySchemaTO = new PlainSchemaTO();
-        externalKeySchemaTO.setKey("externalKey");
-        externalKeySchemaTO.setType(AttrSchemaType.String);
-        externalKeySchemaTO.setReadonly(true);
-        SCHEMA_SERVICE.create(SchemaType.PLAIN, externalKeySchemaTO);
-        PlainSchemaTO anotherExternalKeySchemaTO = new PlainSchemaTO();
-        anotherExternalKeySchemaTO.setKey("anotherExternalKey");
-        anotherExternalKeySchemaTO.setType(AttrSchemaType.String);
-        anotherExternalKeySchemaTO.setReadonly(true);
-        SCHEMA_SERVICE.create(SchemaType.PLAIN, anotherExternalKeySchemaTO);
-        PlainSchemaTO anotherLDAPExternalKeySchemaTO = new PlainSchemaTO();
-        anotherLDAPExternalKeySchemaTO.setKey("anotherLDAPExternalKey");
-        anotherLDAPExternalKeySchemaTO.setType(AttrSchemaType.String);
-        anotherLDAPExternalKeySchemaTO.setReadonly(true);
-        SCHEMA_SERVICE.create(SchemaType.PLAIN, anotherLDAPExternalKeySchemaTO);
-        AnyTypeClassTO minimalUser = ANY_TYPE_CLASS_SERVICE.read("minimal user");
-        minimalUser.getPlainSchemas().add(externalKeySchemaTO.getKey());
-        minimalUser.getPlainSchemas().add(anotherExternalKeySchemaTO.getKey());
-        minimalUser.getPlainSchemas().add(anotherLDAPExternalKeySchemaTO.getKey());
-        ANY_TYPE_CLASS_SERVICE.update(minimalUser);
-        // 2. duplicate rest target resource to have another resource with uid on create
-        ResourceTO restResourceTO = RESOURCE_SERVICE.read(RESOURCE_NAME_REST);
-        restResourceTO.getProvision(AnyTypeKind.USER.name())
-                .ifPresent(p -> p.setUidOnCreate(externalKeySchemaTO.getKey()));
-        restResourceTO.setPropagationPriority(null);
-        RESOURCE_SERVICE.update(restResourceTO);
-
-        restResourceTO.setKey(RESOURCE_NAME_REST + "copy");
-        restResourceTO.getProvision(AnyTypeKind.USER.name()).get().setUidOnCreate(anotherExternalKeySchemaTO.getKey());
-        RESOURCE_SERVICE.create(restResourceTO);
-
-        ResourceTO secondRestResourceTO = RESOURCE_SERVICE.read(restResourceTO.getKey());
+        String userType = AnyTypeKind.USER.name();
+        Map<String, String> schemaByResource = Map.of(
+                RESOURCE_NAME_REST, "syncope2013RestUid",
+                RESOURCE_NAME_LDAP, "syncope2013LdapUid",
+                RESOURCE_NAME_TESTDB, "syncope2013TestDbUid");
+        List<ResourceTO> resources = schemaByResource.keySet().stream().map(RESOURCE_SERVICE::read).toList();
+        Map<String, Executable> restoreResources = new HashMap<>();
+        for (ResourceTO resource : resources) {
+            Provision provision = resource.getProvision(userType).orElseThrow();
+            Integer originalPriority = resource.getPropagationPriority();
+            String originalUidOnCreate = provision.getUidOnCreate();
+            restoreResources.put(resource.getKey(), () -> {
+                resource.setPropagationPriority(originalPriority);
+                provision.setUidOnCreate(originalUidOnCreate);
+                RESOURCE_SERVICE.update(resource);
+            });
+        }
@@ -1803,4 +1794,6 @@ public class UserIssuesITCase extends AbstractITCase {
-        ResourceTO ldap = RESOURCE_SERVICE.read(RESOURCE_NAME_LDAP);
-        ldap.setPropagationPriority(null);
-        ldap.getProvision(AnyTypeKind.USER.name()).get().setUidOnCreate(anotherLDAPExternalKeySchemaTO.getKey());
-        RESOURCE_SERVICE.update(ldap);
+        AnyTypeClassTO minimalUser = ANY_TYPE_CLASS_SERVICE.read("minimal user");
+        List<String> schemasToAdd = schemaByResource.values().stream()
+                .filter(schema -> !minimalUser.getPlainSchemas().contains(schema))
+                .toList();
+        List<Executable> cleanup = new ArrayList<>();
+        Throwable failure = null;
@@ -1808,2 +1801,26 @@ public class UserIssuesITCase extends AbstractITCase {
-            // 3. check all uid on create have been populated on the user after successful propagation
-            String username = "testTicket5748" + UUID.randomUUID().toString().substring(0, 5);
+            for (String schema : schemaByResource.values()) {
+                PlainSchemaTO plainSchema = new PlainSchemaTO();
+                plainSchema.setKey(schema);
+                plainSchema.setType(AttrSchemaType.String);
+                plainSchema.setReadonly(true);
+                try (Response response = SCHEMA_SERVICE.create(SchemaType.PLAIN, plainSchema)) {
+                    assertEquals(Response.Status.CREATED.getStatusCode(), response.getStatus(), schema);
+                    cleanup.add(() -> SCHEMA_SERVICE.delete(SchemaType.PLAIN, schema));
+                }
+            }
+
+            cleanup.add(() -> {
+                minimalUser.getPlainSchemas().removeAll(schemasToAdd);
+                ANY_TYPE_CLASS_SERVICE.update(minimalUser);
+            });
+            minimalUser.getPlainSchemas().addAll(schemasToAdd);
+            ANY_TYPE_CLASS_SERVICE.update(minimalUser);
+
+            for (ResourceTO resource : resources) {
+                cleanup.add(restoreResources.get(resource.getKey()));
+                resource.setPropagationPriority(null);
+                resource.getProvision(userType).orElseThrow().setUidOnCreate(schemaByResource.get(resource.getKey()));
+                RESOURCE_SERVICE.update(resource);
+            }
+
+            String username = "syncope2013-" + getUUIDString();
@@ -1821 +1838 @@ public class UserIssuesITCase extends AbstractITCase {
-                            .resources(secondRestResourceTO.getKey())
+                            .resources(RESOURCE_NAME_TESTDB)
@@ -1823,14 +1840,30 @@ public class UserIssuesITCase extends AbstractITCase {
-            ProvisioningResult<UserTO> provisioningResult = null;
-            provisioningResult = createUser(userCR);
-
-            assertEquals(3, provisioningResult.getPropagationStatuses().size());
-            assertTrue(provisioningResult.getPropagationStatuses()
-                    .stream()
-                    .allMatch(pr -> pr.getStatus() == ExecStatus.SUCCESS));
-
-            assertTrue(provisioningResult.getEntity().getPlainAttr(externalKeySchemaTO.getKey()).isPresent());
-            assertTrue(provisioningResult.getEntity().getPlainAttr(anotherExternalKeySchemaTO.getKey()).isPresent());
-            assertTrue(
-                    provisioningResult.getEntity().getPlainAttr(anotherLDAPExternalKeySchemaTO.getKey()).isPresent());
-        } catch (SyncopeClientException sce) {
-            fail("Unexpected exception: " + sce.getMessage());
+            ProvisioningResult<UserTO> result = createUser(userCR);
+            UserTO created = result.getEntity();
+            String userKey = created.getKey();
+            cleanup.add(() -> USER_SERVICE.delete(userKey).close());
+
+            assertEquals(3, result.getPropagationStatuses().size());
+            assertEquals(schemaByResource.keySet(), result.getPropagationStatuses().stream()
+                    .map(PropagationStatus::getResource)
+                    .collect(Collectors.toSet()));
+            result.getPropagationStatuses().forEach(status ->
+                    assertEquals(ExecStatus.SUCCESS, status.getStatus(), status.getResource()));
+
+            UserTO persisted = USER_SERVICE.read(userKey);
+            schemaByResource.forEach((resource, schema) -> {
+                ConnObject external = RESOURCE_SERVICE.readConnObject(resource, userType, userKey);
+                List<String> uids = external.getAttr(Uid.NAME)
+                        .orElseThrow(() -> new AssertionError("Missing external UID on " + resource))
+                        .getValues();
+                assertEquals(1, uids.size(), resource);
+                assertFalse(uids.getFirst().isBlank(), resource);
+                assertEquals(uids, created.getPlainAttr(schema)
+                        .orElseThrow(() -> new AssertionError("Missing " + schema + " in create response"))
+                        .getValues(), schema);
+                assertEquals(uids, persisted.getPlainAttr(schema)
+                        .orElseThrow(() -> new AssertionError("Missing persisted " + schema))
+                        .getValues(), schema);
+            });
+        } catch (RuntimeException | Error e) {
+            failure = e;
+            throw e;
@@ -1838 +1871,9 @@ public class UserIssuesITCase extends AbstractITCase {
-
+            // Unwind setup in reverse order, even when an individual cleanup action fails.
+            try {
+                assertAll("SYNCOPE-2013 cleanup", cleanup.reversed());
+            } catch (RuntimeException | Error e) {
+                if (failure == null) {
+                    throw e;
+                }
+                failure.addSuppressed(e);
+            }
@@ -1840,8 +1880,0 @@ public class UserIssuesITCase extends AbstractITCase {
-        // restore priorities
-        ldap.setPropagationPriority(1);
-        ResourceTO restTargetResource = RESOURCE_SERVICE.read(RESOURCE_NAME_REST);
-        restTargetResource.setPropagationPriority(0);
-        RESOURCE_SERVICE.delete(secondRestResourceTO.getKey());
-        SCHEMA_SERVICE.delete(SchemaType.PLAIN, externalKeySchemaTO.getKey());
-        SCHEMA_SERVICE.delete(SchemaType.PLAIN, anotherExternalKeySchemaTO.getKey());
-        SCHEMA_SERVICE.delete(SchemaType.PLAIN, anotherLDAPExternalKeySchemaTO.getKey());
```

### Follow-up cleanup di issueSYNCOPE2013

Base di questa ripresa confermata dall’operatore. Branch `SYNCOPE-2013`, HEAD `cba207d464bd2087ca2589d55bf8782a5540da52` e modifiche locali preesistenti in `UserIssuesITCase.java`, incluse la formattazione della classe e la conversione parziale a `Runnable`. Il diff sopra documenta il precedente passaggio su `b7faa790df`.

Il cleanup ora usa la lista esistente di `Runnable` in ordine inverso e adatta le azioni al confine di `assertAll` tramite riferimenti a metodo. La configurazione delle risorse viene catturata prima di aggiornarle, nello stesso ciclo che registra il ripristino. Rimosse la mappa separata di ripristino e l’import `HashMap`. Preservato l’errore originario dell’asserzione o del setup quando il cleanup fallisce. Fuori da `issueSYNCOPE2013()` è stata verificata byte per byte l’identità con la copia di partenza, salvo l’import rimosso. Nessuna modifica applicativa, altra modifica di formattazione o nuova dipendenza.

| Comando | Esito |
| --- | --- |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false test-compile` | FAIL nella copia iniziale. JUnit non accettava la `List<Runnable>` in `assertAll`. |
| `mvn -o -B -ntp -pl fit/core-reference -am -Pall -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS. Build degli artefatti allineata al nuovo HEAD. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | PASS. Failsafe ha eseguito 1 test, 0 failure, 0 errori, 0 skip. Il test copre i tre UID e il ripristino delle fixture. Checkstyle, Modernizer e RAT completati. Cargo arrestato e porte FIT libere. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS. |
| `git diff --check` e `git diff --cached --check` | PASS. |

Il deployment riporta `git.commit.id=cba207d464bd2087ca2589d55bf8782a5540da52`. Il JAR di provisioning deployato coincide con il JAR ricostruito. Il test rimane l’unico Java con modifiche unstaged e include le modifiche locali dell’operatore. Nessun aggiornamento Git o remoto da parte di Codex. Le altre regressioni non sono state rieseguite in questo follow-up circoscritto.

### Correzione conseguente alla code review

Baseline operativa `68623f5508a830349f24474199d6cc7f3d8c0a4e`, branch `SYNCOPE-2013`, repository `andrea-patricelli/syncope`. La decisione della review sostituisce l’esecuzione dei candidati UID nei worker per i batch attesi.

- `PriorityPropagationTaskExecutor.java` esegue le prioritarie come prima, poi chiama direttamente il callable nativo per i candidati `CREATE` o `UPDATE` con `uidOnCreate`, solo quando `nullPriorityAsync=false`. Usa il criterio di selezione già presente. Distinti i rimanenti task in una lista sottomessa al pool dopo il completamento della fase 2. Ripristinata inline la sottomissione nativa, con reporter, rifiuto e attesa operativi come prima. Eliminato `submitTask()` e il loop di `Future.get()` dei candidati. Nessun candidato della fase 2 raggiunge il pool.
- `UserIssuesITCase.issueSYNCOPE2013()` esegue le stesse asserzioni per due utenti distinti, con REST/LDAP/TESTDB tutti a priorità null e con REST a priorità 0. Il teardown riporta temporaneamente REST a priorità null prima di cancellare i due utenti, poi ripristina le configurazioni e gli schemi con le azioni già registrate. La correzione del teardown mantiene il percorso applicativo DELETE fuori scope.
- Il diff locale iniziale del FIT rimuoveva quattro righe, una variabile e un catch che rilanciava lo stesso errore. Non cambia l’esito di cleanup. Il diff sotto parte da quel blob locale (`7b30bb8fd6`) e quindi esclude quelle modifiche. Tutto il codice esterno a `issueSYNCOPE2013()` è identico alla copia di partenza. Nessuna modifica di formattazione agli altri test.

#### Comandi e risultati

| Verifica | Comando o evidenza | Esito |
| --- | --- | --- |
| Repository e toolchain | `git rev-parse --show-toplevel HEAD`, `git config --get remote.origin.url`, `git --no-optional-locks status --short --branch --untracked-files=all`, `git diff HEAD --stat`, `java -version`, `mvn -version` | PASS. Branch e SHA confermati, Temurin 21 e Maven 3.9.11. |
| Build della baseline | `mvn -o -B -ntp -pl fit/core-reference -am -Pall -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS. Artefatti installati localmente e JAR di provisioning verificato nel deployment Cargo. Log `/tmp/syncope-r01-review-baseline-build.log`. |
| FIT esteso sulla baseline | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | FAIL. 1 eseguito, 1 failure, 0 errori, 0 skip. `jcmd 390400 Thread.print` ha mostrato una richiesta di creazione in attesa di `Future.get()` nel percorso dei candidati e una cancellazione in attesa dei worker. Failsafe ha riportato un timeout nel cleanup. Lo stack identifica il punto di attesa, non la causa precisa lato database. Log `/tmp/syncope-r01-review-baseline-fit.log`. |
| Ricostruzione e qualità provisioning | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -DskipTests -Dmaven.build.cache.enabled=false package install:install checkstyle:check modernizer:modernizer apache-rat:check tools:verify-legal-files` | PASS. JAR ricompilato e installato. Checkstyle nativo 3.6.0, Modernizer, RAT e verifica legale completati. Log `/tmp/syncope-r01-review-final-build.log`. |
| Primo FIT con executor corretto | Stesso selettore del FIT baseline | FAIL. 1 eseguito, 1 failure, 0 errori, 0 skip. Due timeout di cleanup con REST ancora a priorità 0. `jcmd 394338 Thread.print` mostra due chiamate `DefaultUserProvisioningManager.delete()` in attesa dei worker della fase 3. Il cleanup è stato corretto nel solo FIT. Log `/tmp/syncope-r01-review-final-fit.log` e frame filtrati in `/tmp/syncope-r01-review-cleanup-threads.txt`. |
| FIT finale | Stesso selettore del FIT baseline | PASS. 1 eseguito, 0 failure, 0 errori, 0 skip. Entrambi gli scenari hanno verificato tre SUCCESS e tutti gli UID nella risposta e nella rilettura. Il cleanup si è concluso senza errori. Checkstyle, Modernizer e RAT completati. Log `/tmp/syncope-r01-review-delivery-fit.log`. |
| Regressioni FIT finali | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | PASS. Failsafe attesta 3 eseguiti, 0 failure, 0 errori, 0 skip. Checkstyle, Modernizer e RAT completati. Log `/tmp/syncope-r01-review-delivery-regressions.log`. |
| Verifica legale FIT | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS. |
| Integrità del diff | `git diff --check`, `git diff --cached --check` e `sha256sum -c /tmp/syncope-r01-review-delivery-sources.sha256` | PASS sullo stato finale. I due file Java erano identici prima e dopo i FIT finali. |

Il WAR, il JAR di provisioning ricompilato e la copia effettivamente deployata da Cargo coincidono per il JAR di provisioning. Il JAR starter deployato riporta `git.commit.id=68623f5508a830349f24474199d6cc7f3d8c0a4e`. SHA-256 di `PriorityPropagationTaskExecutor.class` sulla baseline `eb7f6cf5569b52e0608a6d23133819c968a223a559f737187eac82ca91180fe6`, dopo la correzione `d25e09fce5ce8e35eee3c03e3bbc48103919fc993d71ee565a16c219096f1037`. SHA-256 di `AbstractPropagationTaskExecutor.class` invariato, `7e5b93242fbdc0259f397218d03e50f0afd148c5152db03653b2cc4671cb7304`. Cargo è stato avviato e arrestato nel FIT locale autorizzato. Porte FIT libere al termine.

#### Self-review, complessità e rischi residui

- Fasi 1 e 2 sul thread chiamante. Il ramo asincrono salta selezione ed esecuzione della fase 2. I task della fase 3 mantengono callable con dominio, utente e autorità, pool, reporting e rifiuto nativi. Nel ramo sincrono si attendono i future della fase 3 dopo la sottomissione.
- Un esito ordinario di fallimento non prioritario viene riportato dal lifecycle del task e non interrompe la sequenza. Un’eccezione che esce dal callable è loggata e passata al reporter come FAILURE, secondo il pattern approvato. Le regressioni di successo e la self-review non qualificano il caso di errori transazionali.
- La chiamata diretta riusa il contesto transazionale corrente delle prioritarie. Il codice di `DefaultAnyUtils.addAttr()` è transazionale e passa dal bean Spring risolto da `AnyUtilsFactory`. Se un errore marca la transazione condivisa rollback-only, il catch della fase 2 non ripristina la possibilità di commit. Il batch può continuare a tentare propagazioni, mentre la persistenza locale può essere annullata senza annullare gli effetti sui connettori. Nessuna prova mirata del caso rollback-only, nessuna nuova transazione o isolamento introdotto. Il timeout DELETE con priorità miste resta fuori scope e non è corretto dal cambio applicativo.
- Budget rispettato. Due file Java autorizzati, un solo metodo FIT toccato. Zero nuovi metodi, classi, API, dipendenze, executor, lock, configurazioni o fixture. Il passaggio di semplicità ha rimosso l’helper monouso `submitTask()` e riusato il ciclo del FIT e la lista di cleanup. Le suite complete e gli altri backend non sono stati eseguiti.

HEAD invariato. Due file Java unstaged per la correzione, con il ritocco FIT locale preservato. I quattro documenti in `.codex-context/` restano untracked. Durante il lavoro sono comparse modifiche non attribuibili al round a `propagation.adoc` e `usage/core.adoc`, rimaste intatte. La guida modificata descrive la sequenzialità anche con l’header asincrono attivo, mentre il codice e il requisito corrente mantengono il comportamento asincrono. Nessuno staging, commit, cambio ref o scrittura remota.

#### Diff Java completo attribuibile alla correzione

Il diff dell’executor è rispetto a `68623f5508`. Il diff del FIT è rispetto alla copia locale iniziale sopra identificata, per preservare la distinzione dalle quattro righe già rimosse dall’operatore. L’indice è vuoto.

```diff
diff --git a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
index f2cb1f8679..fa6eff79c0 100644
--- a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
+++ b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
@@ -62 +62 @@ import org.springframework.core.task.AsyncTaskExecutor;
- * write uidOnCreate run one at a time, while the other tasks can run concurrently.
+ * write uidOnCreate run sequentially in the caller's thread before the other tasks run concurrently.
@@ -201,6 +201 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-            // tasks related to resources with uidOnCreate will be sequentially executed
-            // then process non-priority resources concurrently...
-            if (!concurrentTasks.isEmpty()) {
-                CompletionService<TaskExec<PropagationTask>> completionService =
-                        new ExecutorCompletionService<>(taskExecutor);
-                List<Future<TaskExec<PropagationTask>>> futures = new ArrayList<>();
+            if (!nullPriorityAsync) {
@@ -207,0 +203 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+                List<PropagationTaskInfo> remainingTasks = new ArrayList<>();
@@ -210,2 +206 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-                    if (!nullPriorityAsync
-                            && (taskInfo.getOperation() == ResourceOperation.CREATE
+                    if ((taskInfo.getOperation() == ResourceOperation.CREATE
@@ -218,2 +213 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-                        submitTask(completionService, taskInfo, reporter, executor, nullPriorityAsync)
-                                .ifPresent(futures::add);
+                        remainingTasks.add(taskInfo);
@@ -223,12 +217,28 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-                // ...waiting for all callables to complete, if async processing was not required
-                if (!nullPriorityAsync) {
-                    for (PropagationTaskInfo taskInfo : uidOnCreateTasks) {
-                        Optional<Future<TaskExec<PropagationTask>>> future =
-                                submitTask(completionService, taskInfo, reporter, executor, false);
-                        if (future.isPresent()) {
-                            try {
-                                future.get().get();
-                            } catch (Exception e) {
-                                LOG.error("While submitting task with uid on create sequential execution: {}", taskInfo,
-                                        e);
-                            }
+                uidOnCreateTasks.forEach(taskInfo -> {
+                    try {
+                        newPropagationTaskCallable(taskInfo, reporter, executor).call();
+                    } catch (Exception e) {
+                        LOG.error("Unexpected exception", e);
+                        reporter.onSuccessOrNonPriorityResourceFailures(
+                                taskInfo, ExecStatus.FAILURE, e.getMessage(), null, null, null);
+                    }
+                });
+                concurrentTasks = remainingTasks;
+            }
+
+            if (!concurrentTasks.isEmpty()) {
+                CompletionService<TaskExec<PropagationTask>> completionService =
+                        new ExecutorCompletionService<>(taskExecutor);
+                List<Future<TaskExec<PropagationTask>>> futures = new ArrayList<>();
+
+                concurrentTasks.forEach(taskInfo -> {
+                    String domain = AuthContextUtils.getDomain();
+                    Set<SyncopeGrantedAuthority> authorities = authDataAccessor.getAuthorities(executor, null);
+
+                    try {
+                        futures.add(completionService.submit(
+                                newPropagationTaskCallable(taskInfo, reporter, domain, executor, authorities)));
+
+                        if (nullPriorityAsync) {
+                            reporter.onSuccessOrNonPriorityResourceFailures(
+                                    taskInfo, ExecStatus.CREATED, null, null, null, null);
@@ -235,0 +246,3 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+                    } catch (Exception e) {
+                        LOG.error("While submitting task for async execution: {}", taskInfo, e);
+                        rejected(taskInfo, e.getMessage(), reporter, executor);
@@ -236,0 +250 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+                });
@@ -237,0 +252 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
+                if (!nullPriorityAsync) {
@@ -254,25 +268,0 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-
-    private Optional<Future<TaskExec<PropagationTask>>> submitTask(
-            final CompletionService<TaskExec<PropagationTask>> completionService,
-            final PropagationTaskInfo taskInfo,
-            final PropagationReporter reporter,
-            final String executor,
-            final boolean nullPriorityAsync) {
-
-        String domain = AuthContextUtils.getDomain();
-        Set<SyncopeGrantedAuthority> authorities = authDataAccessor.getAuthorities(executor, null);
-
-        try {
-            Future<TaskExec<PropagationTask>> future = completionService.submit(
-                    newPropagationTaskCallable(taskInfo, reporter, domain, executor, authorities));
-            if (nullPriorityAsync) {
-                reporter.onSuccessOrNonPriorityResourceFailures(
-                        taskInfo, ExecStatus.CREATED, null, null, null, null);
-            }
-            return Optional.of(future);
-        } catch (Exception e) {
-            LOG.error("While submitting task for async execution: {}", taskInfo, e);
-            rejected(taskInfo, e.getMessage(), reporter, executor);
-            return Optional.empty();
-        }
-    }
--- a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
+++ b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
@@ -2102,0 +2103 @@
+        Runnable resetRestPriority = null;
@@ -2136,41 +2137,56 @@
-            String username = "syncope2013-" + getUUIDString();
-            UserCR userCR =
-                    new UserCR.Builder(SyncopeConstants.ROOT_REALM, username + "@test.com").password("Password123")
-                            .plainAttr(new Attr.Builder("firstname").value(username).build())
-                            .plainAttr(new Attr.Builder("surname").value(username).build())
-                            .plainAttr(new Attr.Builder("email").value(username + "@test.com").build())
-                            .plainAttr(new Attr.Builder("ctype").value("00e09000000iZP5AAM").build())
-                            .plainAttr(new Attr.Builder("fullname").value(username).build())
-                            .plainAttr(new Attr.Builder("aLong").value("10").build())
-                            .plainAttr(new Attr.Builder("userId").value(username + "@test.com").build())
-                            .resources(RESOURCE_NAME_REST)
-                            .resources(RESOURCE_NAME_LDAP)
-                            .resources(RESOURCE_NAME_TESTDB)
-                            .build();
-            ProvisioningResult<UserTO> result = createUser(userCR);
-            UserTO created = result.getEntity();
-            String userKey = created.getKey();
-            cleanup.add(() -> USER_SERVICE.delete(userKey).close());
-
-            assertEquals(3, result.getPropagationStatuses().size());
-            assertEquals(schemaByResource.keySet(), result.getPropagationStatuses().stream()
-                    .map(PropagationStatus::getResource)
-                    .collect(Collectors.toSet()));
-            result.getPropagationStatuses().forEach(status ->
-                    assertEquals(ExecStatus.SUCCESS, status.getStatus(), status.getResource()));
-
-            UserTO persisted = USER_SERVICE.read(userKey);
-            schemaByResource.forEach((resource, schema) -> {
-                ConnObject external = RESOURCE_SERVICE.readConnObject(resource, userType, userKey);
-                List<String> uids = external.getAttr(Uid.NAME)
-                        .orElseThrow(() -> new AssertionError("Missing external UID on " + resource))
-                        .getValues();
-                assertEquals(1, uids.size(), resource);
-                assertFalse(uids.getFirst().isBlank(), resource);
-                assertEquals(uids, created.getPlainAttr(schema)
-                        .orElseThrow(() -> new AssertionError("Missing " + schema + " in create response"))
-                        .getValues(), schema);
-                assertEquals(uids, persisted.getPlainAttr(schema)
-                        .orElseThrow(() -> new AssertionError("Missing persisted " + schema))
-                        .getValues(), schema);
-            });
+            for (boolean prioritizeRest : List.of(false, true)) {
+                if (prioritizeRest) {
+                    ResourceTO rest = resources.stream()
+                            .filter(resource -> RESOURCE_NAME_REST.equals(resource.getKey()))
+                            .findFirst().orElseThrow();
+                    resetRestPriority = () -> {
+                        rest.setPropagationPriority(null);
+                        RESOURCE_SERVICE.update(rest);
+                    };
+                    rest.setPropagationPriority(0);
+                    RESOURCE_SERVICE.update(rest);
+                }
+
+                String username = "syncope2013-" + getUUIDString();
+                UserCR userCR =
+                        new UserCR.Builder(SyncopeConstants.ROOT_REALM, username + "@test.com")
+                                .password("Password123")
+                                .plainAttr(new Attr.Builder("firstname").value(username).build())
+                                .plainAttr(new Attr.Builder("surname").value(username).build())
+                                .plainAttr(new Attr.Builder("email").value(username + "@test.com").build())
+                                .plainAttr(new Attr.Builder("ctype").value("00e09000000iZP5AAM").build())
+                                .plainAttr(new Attr.Builder("fullname").value(username).build())
+                                .plainAttr(new Attr.Builder("aLong").value("10").build())
+                                .plainAttr(new Attr.Builder("userId").value(username + "@test.com").build())
+                                .resources(RESOURCE_NAME_REST)
+                                .resources(RESOURCE_NAME_LDAP)
+                                .resources(RESOURCE_NAME_TESTDB)
+                                .build();
+                ProvisioningResult<UserTO> result = createUser(userCR);
+                UserTO created = result.getEntity();
+                String userKey = created.getKey();
+                cleanup.add(() -> USER_SERVICE.delete(userKey).close());
+
+                assertEquals(3, result.getPropagationStatuses().size());
+                assertEquals(schemaByResource.keySet(), result.getPropagationStatuses().stream()
+                        .map(PropagationStatus::getResource)
+                        .collect(Collectors.toSet()));
+                result.getPropagationStatuses().forEach(status ->
+                        assertEquals(ExecStatus.SUCCESS, status.getStatus(), status.getResource()));
+
+                UserTO persisted = USER_SERVICE.read(userKey);
+                schemaByResource.forEach((resource, schema) -> {
+                    ConnObject external = RESOURCE_SERVICE.readConnObject(resource, userType, userKey);
+                    List<String> uids = external.getAttr(Uid.NAME)
+                            .orElseThrow(() -> new AssertionError("Missing external UID on " + resource))
+                            .getValues();
+                    assertEquals(1, uids.size(), resource);
+                    assertFalse(uids.getFirst().isBlank(), resource);
+                    assertEquals(uids, created.getPlainAttr(schema)
+                            .orElseThrow(() -> new AssertionError("Missing " + schema + " in create response"))
+                            .getValues(), schema);
+                    assertEquals(uids, persisted.getPlainAttr(schema)
+                            .orElseThrow(() -> new AssertionError("Missing persisted " + schema))
+                            .getValues(), schema);
+                });
+            }
@@ -2177,0 +2194,4 @@
+            if (resetRestPriority != null) {
+                // Delete both users with all resources at null priority.
+                cleanup.add(resetRestPriority);
+            }
```

### Follow-up della review sul FIT

L’operatore ha chiesto due metodi di test indipendenti al posto del ciclo sugli scenari. Su `SYNCOPE-2013`, HEAD `68623f5508a830349f24474199d6cc7f3d8c0a4e`, `issueSYNCOPE2013()` verifica tutte le priorità null e `issueSYNCOPE2013WithPrioritizedRest()` verifica REST a priorità 0. Ogni test prepara e ripristina le proprie fixture e verifica i tre UID. Solo il secondo riporta REST a null prima della cancellazione. Un metodo di test aggiunto su richiesta esplicita, zero helper, classi o dipendenze aggiunti. Executor, altri test e formattazione esterna ai due metodi preservati.

| Comando | Esito |
| --- | --- |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013+issueSYNCOPE2013WithPrioritizedRest+issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | PASS. Nei report Failsafe 5 test, 0 failure, 0 errori, 0 skip. JAR di provisioning deployato identico al JAR ricostruito nella correzione precedente. Cargo arrestato e porte FIT libere. Log `/tmp/syncope-r01-split-test.log`. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false test-compile checkstyle:check modernizer:modernizer apache-rat:check tools:verify-legal-files` | Compilazione, Checkstyle, Modernizer e RAT PASS dopo la rimozione di una riga vuota aggiunta a fine classe. Il bytecode FIT resta identico, `sha256sum -c /tmp/syncope-r01-split-tested-class.sha256` PASS. La verifica legale in questa invocazione è fallita perché riceveva una directory di classi. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS sul WAR prodotto dal verify. |
| `git diff --check` e `git diff --cached --check` | PASS. Nessuno staging o altra scrittura Git. |

Il diff seguente riguarda solo questo follow-up, rispetto al FIT verificato nella sezione precedente. Lo stato locale comprende anche la correzione applicativa precedente e le modifiche della guida già segnalate, lasciate intatte.

```diff
--- a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
+++ b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
@@ -2103 +2102,0 @@
-        Runnable resetRestPriority = null;
@@ -2137,11 +2136,70 @@
-            for (boolean prioritizeRest : List.of(false, true)) {
-                if (prioritizeRest) {
-                    ResourceTO rest = resources.stream()
-                            .filter(resource -> RESOURCE_NAME_REST.equals(resource.getKey()))
-                            .findFirst().orElseThrow();
-                    resetRestPriority = () -> {
-                        rest.setPropagationPriority(null);
-                        RESOURCE_SERVICE.update(rest);
-                    };
-                    rest.setPropagationPriority(0);
-                    RESOURCE_SERVICE.update(rest);
+            String username = "syncope2013-" + getUUIDString();
+            UserCR userCR =
+                    new UserCR.Builder(SyncopeConstants.ROOT_REALM, username + "@test.com")
+                            .password("Password123")
+                            .plainAttr(new Attr.Builder("firstname").value(username).build())
+                            .plainAttr(new Attr.Builder("surname").value(username).build())
+                            .plainAttr(new Attr.Builder("email").value(username + "@test.com").build())
+                            .plainAttr(new Attr.Builder("ctype").value("00e09000000iZP5AAM").build())
+                            .plainAttr(new Attr.Builder("fullname").value(username).build())
+                            .plainAttr(new Attr.Builder("aLong").value("10").build())
+                            .plainAttr(new Attr.Builder("userId").value(username + "@test.com").build())
+                            .resources(RESOURCE_NAME_REST)
+                            .resources(RESOURCE_NAME_LDAP)
+                            .resources(RESOURCE_NAME_TESTDB)
+                            .build();
+            ProvisioningResult<UserTO> result = createUser(userCR);
+            UserTO created = result.getEntity();
+            String userKey = created.getKey();
+            cleanup.add(() -> USER_SERVICE.delete(userKey).close());
+
+            assertEquals(3, result.getPropagationStatuses().size());
+            assertEquals(schemaByResource.keySet(), result.getPropagationStatuses().stream()
+                    .map(PropagationStatus::getResource)
+                    .collect(Collectors.toSet()));
+            result.getPropagationStatuses().forEach(status ->
+                    assertEquals(ExecStatus.SUCCESS, status.getStatus(), status.getResource()));
+
+            UserTO persisted = USER_SERVICE.read(userKey);
+            schemaByResource.forEach((resource, schema) -> {
+                ConnObject external = RESOURCE_SERVICE.readConnObject(resource, userType, userKey);
+                List<String> uids = external.getAttr(Uid.NAME)
+                        .orElseThrow(() -> new AssertionError("Missing external UID on " + resource))
+                        .getValues();
+                assertEquals(1, uids.size(), resource);
+                assertFalse(uids.getFirst().isBlank(), resource);
+                assertEquals(uids, created.getPlainAttr(schema)
+                        .orElseThrow(() -> new AssertionError("Missing " + schema + " in create response"))
+                        .getValues(), schema);
+                assertEquals(uids, persisted.getPlainAttr(schema)
+                        .orElseThrow(() -> new AssertionError("Missing persisted " + schema))
+                        .getValues(), schema);
+            });
+        } finally {
+            assertAll("SYNCOPE-2013 cleanup", cleanup.reversed().stream().map(action -> action::run));
+        }
+    }
+
+    @Test
+    public void issueSYNCOPE2013WithPrioritizedRest() {
+        String userType = AnyTypeKind.USER.name();
+        Map<String, String> schemaByResource = Map.of(
+                RESOURCE_NAME_REST, "syncope2013RestUid",
+                RESOURCE_NAME_LDAP, "syncope2013LdapUid",
+                RESOURCE_NAME_TESTDB, "syncope2013TestDbUid");
+        List<ResourceTO> resources = schemaByResource.keySet().stream().map(RESOURCE_SERVICE::read).toList();
+
+        AnyTypeClassTO minimalUser = ANY_TYPE_CLASS_SERVICE.read("minimal user");
+        List<String> schemasToAdd = schemaByResource.values().stream()
+                .filter(schema -> !minimalUser.getPlainSchemas().contains(schema))
+                .toList();
+        List<Runnable> cleanup = new ArrayList<>();
+        try {
+            for (String schema : schemaByResource.values()) {
+                PlainSchemaTO plainSchema = new PlainSchemaTO();
+                plainSchema.setKey(schema);
+                plainSchema.setType(AttrSchemaType.String);
+                plainSchema.setReadonly(true);
+                try (Response response = SCHEMA_SERVICE.create(SchemaType.PLAIN, plainSchema)) {
+                    assertEquals(Response.Status.CREATED.getStatusCode(), response.getStatus(), schema);
+                    cleanup.add(() -> SCHEMA_SERVICE.delete(SchemaType.PLAIN, schema));
@@ -2149,42 +2207,17 @@
-
-                String username = "syncope2013-" + getUUIDString();
-                UserCR userCR =
-                        new UserCR.Builder(SyncopeConstants.ROOT_REALM, username + "@test.com")
-                                .password("Password123")
-                                .plainAttr(new Attr.Builder("firstname").value(username).build())
-                                .plainAttr(new Attr.Builder("surname").value(username).build())
-                                .plainAttr(new Attr.Builder("email").value(username + "@test.com").build())
-                                .plainAttr(new Attr.Builder("ctype").value("00e09000000iZP5AAM").build())
-                                .plainAttr(new Attr.Builder("fullname").value(username).build())
-                                .plainAttr(new Attr.Builder("aLong").value("10").build())
-                                .plainAttr(new Attr.Builder("userId").value(username + "@test.com").build())
-                                .resources(RESOURCE_NAME_REST)
-                                .resources(RESOURCE_NAME_LDAP)
-                                .resources(RESOURCE_NAME_TESTDB)
-                                .build();
-                ProvisioningResult<UserTO> result = createUser(userCR);
-                UserTO created = result.getEntity();
-                String userKey = created.getKey();
-                cleanup.add(() -> USER_SERVICE.delete(userKey).close());
-
-                assertEquals(3, result.getPropagationStatuses().size());
-                assertEquals(schemaByResource.keySet(), result.getPropagationStatuses().stream()
-                        .map(PropagationStatus::getResource)
-                        .collect(Collectors.toSet()));
-                result.getPropagationStatuses().forEach(status ->
-                        assertEquals(ExecStatus.SUCCESS, status.getStatus(), status.getResource()));
-
-                UserTO persisted = USER_SERVICE.read(userKey);
-                schemaByResource.forEach((resource, schema) -> {
-                    ConnObject external = RESOURCE_SERVICE.readConnObject(resource, userType, userKey);
-                    List<String> uids = external.getAttr(Uid.NAME)
-                            .orElseThrow(() -> new AssertionError("Missing external UID on " + resource))
-                            .getValues();
-                    assertEquals(1, uids.size(), resource);
-                    assertFalse(uids.getFirst().isBlank(), resource);
-                    assertEquals(uids, created.getPlainAttr(schema)
-                            .orElseThrow(() -> new AssertionError("Missing " + schema + " in create response"))
-                            .getValues(), schema);
-                    assertEquals(uids, persisted.getPlainAttr(schema)
-                            .orElseThrow(() -> new AssertionError("Missing persisted " + schema))
-                            .getValues(), schema);
+            }
+
+            cleanup.add(() -> {
+                minimalUser.getPlainSchemas().removeAll(schemasToAdd);
+                ANY_TYPE_CLASS_SERVICE.update(minimalUser);
+            });
+            minimalUser.getPlainSchemas().addAll(schemasToAdd);
+            ANY_TYPE_CLASS_SERVICE.update(minimalUser);
+
+            for (ResourceTO resource : resources) {
+                Provision provision = resource.getProvision(userType).orElseThrow();
+                Integer originalPriority = resource.getPropagationPriority();
+                String originalUidOnCreate = provision.getUidOnCreate();
+                cleanup.add(() -> {
+                    resource.setPropagationPriority(originalPriority);
+                    provision.setUidOnCreate(originalUidOnCreate);
+                    RESOURCE_SERVICE.update(resource);
@@ -2191,0 +2225,3 @@
+                resource.setPropagationPriority(RESOURCE_NAME_REST.equals(resource.getKey()) ? 0 : null);
+                provision.setUidOnCreate(schemaByResource.get(resource.getKey()));
+                RESOURCE_SERVICE.update(resource);
@@ -2192,0 +2229,51 @@
+
+            String username = "syncope2013-" + getUUIDString();
+            UserCR userCR =
+                    new UserCR.Builder(SyncopeConstants.ROOT_REALM, username + "@test.com")
+                            .password("Password123")
+                            .plainAttr(new Attr.Builder("firstname").value(username).build())
+                            .plainAttr(new Attr.Builder("surname").value(username).build())
+                            .plainAttr(new Attr.Builder("email").value(username + "@test.com").build())
+                            .plainAttr(new Attr.Builder("ctype").value("00e09000000iZP5AAM").build())
+                            .plainAttr(new Attr.Builder("fullname").value(username).build())
+                            .plainAttr(new Attr.Builder("aLong").value("10").build())
+                            .plainAttr(new Attr.Builder("userId").value(username + "@test.com").build())
+                            .resources(RESOURCE_NAME_REST)
+                            .resources(RESOURCE_NAME_LDAP)
+                            .resources(RESOURCE_NAME_TESTDB)
+                            .build();
+            ProvisioningResult<UserTO> result = createUser(userCR);
+            UserTO created = result.getEntity();
+            String userKey = created.getKey();
+            cleanup.add(() -> USER_SERVICE.delete(userKey).close());
+            ResourceTO rest = resources.stream()
+                    .filter(resource -> RESOURCE_NAME_REST.equals(resource.getKey()))
+                    .findFirst().orElseThrow();
+            cleanup.add(() -> {
+                // Delete with all resources at null priority.
+                rest.setPropagationPriority(null);
+                RESOURCE_SERVICE.update(rest);
+            });
+
+            assertEquals(3, result.getPropagationStatuses().size());
+            assertEquals(schemaByResource.keySet(), result.getPropagationStatuses().stream()
+                    .map(PropagationStatus::getResource)
+                    .collect(Collectors.toSet()));
+            result.getPropagationStatuses().forEach(status ->
+                    assertEquals(ExecStatus.SUCCESS, status.getStatus(), status.getResource()));
+
+            UserTO persisted = USER_SERVICE.read(userKey);
+            schemaByResource.forEach((resource, schema) -> {
+                ConnObject external = RESOURCE_SERVICE.readConnObject(resource, userType, userKey);
+                List<String> uids = external.getAttr(Uid.NAME)
+                        .orElseThrow(() -> new AssertionError("Missing external UID on " + resource))
+                        .getValues();
+                assertEquals(1, uids.size(), resource);
+                assertFalse(uids.getFirst().isBlank(), resource);
+                assertEquals(uids, created.getPlainAttr(schema)
+                        .orElseThrow(() -> new AssertionError("Missing " + schema + " in create response"))
+                        .getValues(), schema);
+                assertEquals(uids, persisted.getPlainAttr(schema)
+                        .orElseThrow(() -> new AssertionError("Missing persisted " + schema))
+                        .getValues(), schema);
+            });
@@ -2194,4 +2280,0 @@
-            if (resetRestPriority != null) {
-                // Delete both users with all resources at null priority.
-                cleanup.add(resetRestPriority);
-            }
```

### Revisione di nullPriorityAsync

Baseline operativa `1e2d76854bfe63c3c01bd1abcd9439b48d57a2a4` su `SYNCOPE-2013`, repository `andrea-patricelli/syncope`. La nuova decisione approvata richiede la fase 2 anche con header `X-Syncope-Null-Priority-Async: true`.

- In `PriorityPropagationTaskExecutor.java` è stata rimossa la condizione esterna della fase 2 e aggiornata la Javadoc. Criterio di selezione e reporting restano quelli esistenti. I candidati sono eseguiti nel thread chiamante e terminano prima che la fase 3 sottometta gli altri task. I blocchi delle fasi 1 e 3 sono identici byte per byte alla baseline. Comportamento DELETE preservato.
- In `UserIssuesITCase.java`, `issueSYNCOPE2013()` ha due invocazioni JUnit. Il caso con header `true` usa il client dedicato e `SyncopeClient.nullPriorityAsync()` di `UserITCase.async()`. Setup, asserzioni e cleanup sono condivisi con il caso originale senza header. I tre SUCCESS sono verificati direttamente nella risposta, prima della lettura successiva. Le asserzioni su tutti gli UID nella risposta e nello stato persistito sono invariate. `issueSYNCOPE2013WithPriority()` è identico alla baseline.
- Due file Java toccati. Nessun nuovo metodo, classe, executor, lock, transazione, astrazione o dipendenza. Il test esistente è parametrizzato con JUnit già presente. La fase 2 partecipa al contesto transazionale esistente e aggiunge al tempo della richiesta il tempo dei candidati anche quando l’header vale true. Il caso rollback-only resta fuori da questa verifica runtime. F03 e F04 restano fuori ambito. Guide, Project Context, workflow e istruzioni intatti.

| Verifica | Comando o evidenza | Esito |
| --- | --- | --- |
| Repository e stato iniziale | `git rev-parse --show-toplevel HEAD`, `git config --get remote.origin.url`, `git --no-optional-locks status --short --branch --untracked-files=all`, `git diff HEAD --stat` | PASS. Branch e SHA confermati, nessuna modifica tracciata iniziale. |
| Build della baseline | `mvn -o -B -ntp -pl fit/core-reference -am -Pall -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS. Artefatti baseline ricostruiti, log `/tmp/syncope-r01-async-baseline-build.log`. |
| FIT baseline | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | FAIL atteso. Due invocazioni eseguite, una failure, zero errori e zero skip. L’invocazione senza header è passata. Con header true il risultato immediato per LDAP era CREATED invece di SUCCESS. Log `/tmp/syncope-r01-async-baseline-fit.log`. |
| Build e qualità provisioning | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -DskipTests -Dmaven.build.cache.enabled=false package install:install checkstyle:check modernizer:modernizer apache-rat:check tools:verify-legal-files` | PASS. JAR ricompilato e installato. Checkstyle nativo senza violazioni, Modernizer, RAT e verifica legale completati. Log `/tmp/syncope-r01-async-final-build.log`. |
| FIT e regressioni finali | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013+issueSYNCOPE2013WithPriority+issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | PASS. Failsafe attesta sei esecuzioni, zero failure, zero errori e zero skip. Passati i due casi del test parametrizzato, lo scenario con priorità e le tre regressioni. Checkstyle, Modernizer e RAT completati. Log `/tmp/syncope-r01-async-final-fit.log`. |
| Verifica legale FIT | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS, log `/tmp/syncope-r01-async-final-legal.log`. |
| Integrità e self-review | `git diff --check`, `git diff --cached --check`, `sha256sum -c /tmp/syncope-r01-async-final-sources.sha256`, confronto del diff e di fasi 1 e 3 con `git show` | PASS. File Java stabili durante il FIT. Il diff applicativo ignorando il rientro rimuove solo la guardia della fase 2 e corregge la Javadoc. |

Il JAR di provisioning utilizzato da Cargo coincide con il JAR ricompilato e con quello incorporato nel WAR. Il JAR starter deployato riporta `git.commit.id=1e2d76854bfe63c3c01bd1abcd9439b48d57a2a4`. SHA-256 di `PriorityPropagationTaskExecutor.class` sulla baseline `d25e09fce5ce8e35eee3c03e3bbc48103919fc993d71ee565a16c219096f1037` e sulla correzione `ba566dd82e5bd98141040184687479a394f290a831cd1b575da07b87630b5f88`. SHA-256 di `AbstractPropagationTaskExecutor.class` invariato, `7e5b93242fbdc0259f397218d03e50f0afd148c5152db03653b2cc4671cb7304`. Cargo è stato arrestato e le porte FIT risultano libere.

HEAD invariato su `SYNCOPE-2013`. Due file Java modificati e unstaged. Quattro documenti preesistenti in `.codex-context/` non tracciati. È stata aggiornata solo questa sezione del round. Nessuno staging, commit, cambio ref o scrittura remota.

#### Diff Java completo rispetto a 1e2d76854b

```diff
diff --git a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
index fa6eff79c0..f08dd2dfcd 100644
--- a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
+++ b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
@@ -61,2 +61,2 @@ import org.springframework.core.task.AsyncTaskExecutor;
- * Tasks related to resources with NULL priority run after prioritized tasks. When the caller waits, tasks that may
- * write uidOnCreate run sequentially in the caller's thread before the other tasks run concurrently.
+ * Tasks related to resources with NULL priority run after prioritized tasks. Tasks that may write uidOnCreate run
+ * sequentially in the caller's thread before the other tasks run concurrently, regardless of nullPriorityAsync.
@@ -201,3 +201,14 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-            if (!nullPriorityAsync) {
-                List<PropagationTaskInfo> uidOnCreateTasks = new ArrayList<>();
-                List<PropagationTaskInfo> remainingTasks = new ArrayList<>();
+            List<PropagationTaskInfo> uidOnCreateTasks = new ArrayList<>();
+            List<PropagationTaskInfo> remainingTasks = new ArrayList<>();
+
+            concurrentTasks.forEach(taskInfo -> {
+                if ((taskInfo.getOperation() == ResourceOperation.CREATE
+                        || taskInfo.getOperation() == ResourceOperation.UPDATE)
+                        && taskInfo.getResource().getProvisionByAnyType(taskInfo.getAnyType())
+                        .filter(provision -> StringUtils.isNotBlank(provision.getUidOnCreate()))
+                        .isPresent()) {
+                    uidOnCreateTasks.add(taskInfo);
+                } else {
+                    remainingTasks.add(taskInfo);
+                }
+            });
@@ -205,23 +216,10 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-                concurrentTasks.forEach(taskInfo -> {
-                    if ((taskInfo.getOperation() == ResourceOperation.CREATE
-                            || taskInfo.getOperation() == ResourceOperation.UPDATE)
-                            && taskInfo.getResource().getProvisionByAnyType(taskInfo.getAnyType())
-                            .filter(provision -> StringUtils.isNotBlank(provision.getUidOnCreate()))
-                            .isPresent()) {
-                        uidOnCreateTasks.add(taskInfo);
-                    } else {
-                        remainingTasks.add(taskInfo);
-                    }
-                });
-
-                uidOnCreateTasks.forEach(taskInfo -> {
-                    try {
-                        newPropagationTaskCallable(taskInfo, reporter, executor).call();
-                    } catch (Exception e) {
-                        LOG.error("Unexpected exception", e);
-                        reporter.onSuccessOrNonPriorityResourceFailures(
-                                taskInfo, ExecStatus.FAILURE, e.getMessage(), null, null, null);
-                    }
-                });
-                concurrentTasks = remainingTasks;
-            }
+            uidOnCreateTasks.forEach(taskInfo -> {
+                try {
+                    newPropagationTaskCallable(taskInfo, reporter, executor).call();
+                } catch (Exception e) {
+                    LOG.error("Unexpected exception", e);
+                    reporter.onSuccessOrNonPriorityResourceFailures(
+                            taskInfo, ExecStatus.FAILURE, e.getMessage(), null, null, null);
+                }
+            });
+            concurrentTasks = remainingTasks;
diff --git a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
index 6fcc696b77..e466efbfac 100644
--- a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
+++ b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
@@ -125,0 +126,2 @@ import org.junit.jupiter.api.Test;
+import org.junit.jupiter.params.ParameterizedTest;
+import org.junit.jupiter.params.provider.ValueSource;
@@ -2089,2 +2091,3 @@ public class UserIssuesITCase extends AbstractITCase {
-    @Test
-    public void issueSYNCOPE2013() {
+    @ParameterizedTest
+    @ValueSource(booleans = { false, true })
+    public void issueSYNCOPE2013(final boolean nullPriorityAsync) {
@@ -2151 +2154,12 @@ public class UserIssuesITCase extends AbstractITCase {
-            ProvisioningResult<UserTO> result = createUser(userCR);
+            ProvisioningResult<UserTO> result;
+            if (nullPriorityAsync) {
+                SyncopeClient asyncClient = CLIENT_FACTORY.create(ADMIN_UNAME, ADMIN_PWD);
+                UserService asyncService = SyncopeClient.nullPriorityAsync(
+                        asyncClient.getService(UserService.class), true);
+                try (Response response = asyncService.create(userCR)) {
+                    result = response.readEntity(new GenericType<>() {
+                    });
+                }
+            } else {
+                result = createUser(userCR);
+            }
```

### Ulteriore review sulle operazioni con uidOnCreate

Branch `SYNCOPE-2013`, HEAD `1e2d76854bfe63c3c01bd1abcd9439b48d57a2a4`. Le due modifiche Java locali iniziali coincidevano byte per byte con la revisione precedente dell’header asincrono. Sono state preservate. La nuova decisione approvata rende la fase 2 indipendente sia da `nullPriorityAsync` sia da `ResourceOperation`.

- In `PriorityPropagationTaskExecutor.java` la fase 2 seleziona direttamente il provision dell’AnyType e il suo `uidOnCreate` non blank. Rimossi il filtro sull’operazione e l’import `ResourceOperation` inutilizzato. La guardia sull’header era già stata rimossa nella copia di lavoro. Le fasi 1 e 3 sono state confrontate con la copia di partenza e sono identiche byte per byte. I candidati sono esclusi dalla lista del pool, usano il callable diretto e mantengono il reporting dell’esito e il proseguimento dopo i normali fallimenti non prioritari. Nessuna modifica alla logica interna delle operazioni o agli altri executor e componenti.
- I due FIT esistenti verificano, per ciascuna configurazione di priorità, il `DEPROVISION` con e senza header `true`. Un solo `ResourceDR` comprende le tre risorse per ogni invocazione. Le asserzioni di creazione restano invariate. Per DELETE verificati esattamente i tre resource key del batch, i tre status HTTP di SUCCESS, l’esistenza dell’utente e l’assenza dei tre attributi in una nuova lettura immediata. Le priorità restano quelle dello scenario nella richiesta DEPROVISION. Il reset già presente nel FIT misto è limitato al teardown.
- Complexity accounting. Due file Java toccati e due metodi FIT esistenti estesi, nessun nuovo metodo, classe, executor, transazione, lock, astrazione o dipendenza. Il test misto è parametrizzato con JUnit già presente. Il confronto del diff conferma che gli altri test sono intatti e che nessun candidato con provision configurato è sottomesso al pool, a prescindere da header e operazione. F03 e F04 restano fuori ambito.
- Verifica documentale in sola lettura. Le sezioni esistenti confermano l’attesa per `uidOnCreate` anche con header true. La frase sul fallimento del primo task sequenziale in `concepts/provisioning/propagation.adoc` si applica al fail-fast delle risorse prioritarie e va letta con tale limite. I fallimenti ordinari della fase 2 sono non bloccanti. Nessuna modifica alla guida.
- Rischio residuo. Un errore di persistenza può rendere rollback-only la transazione condivisa, anche nel percorso nativo `removeAttr()`. La prosecuzione del batch non recupera il commit e gli effetti esterni possono già essere avvenuti. I FIT eseguiti verificano i percorsi di successo, senza qualificare questa condizione a runtime.

| Verifica | Comando o evidenza | Esito |
| --- | --- | --- |
| Repository e stato iniziale | `git rev-parse --show-toplevel HEAD`, `git config --get remote.origin.url`, `git --no-optional-locks status --short --branch --untracked-files=all`, `git diff HEAD --stat`, `sha256sum -c /tmp/syncope-r01-async-final-sources.sha256` | PASS. Branch, SHA e corrispondenza delle modifiche iniziali con la precedente revisione verificati. |
| Build della produzione di partenza | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS. Log `/tmp/syncope-r01-delete-baseline-build.log`. |
| Prima compilazione FIT | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013'` | FAIL di compilazione prima di Cargo. Il valore della risorsa nel batch è un Object. Adeguato il messaggio dell’assert prima della prova runtime. Log `/tmp/syncope-r01-delete-baseline-fit.log`. |
| FIT sulla produzione di partenza | Stesso selettore della prima compilazione FIT | FAIL atteso. Due esecuzioni, due failure, zero errori e zero skip. Senza header l’UID TESTDB era ancora presente dopo DEPROVISION. Con header true REST ha riportato 201 invece di 200. JAR della revisione asincrona conservato e corrispondente al deployment. Log `/tmp/syncope-r01-delete-baseline-runtime.log`. |
| Build e qualità provisioning finale | `mvn -o -B -ntp -f core/provisioning-java/pom.xml -DskipTests -Dmaven.build.cache.enabled=false package install:install checkstyle:check modernizer:modernizer apache-rat:check tools:verify-legal-files` | PASS. JAR ricompilato e installato. Checkstyle nativo senza violazioni, Modernizer, RAT e verifica legale completati. Log `/tmp/syncope-r01-delete-final-build.log`. |
| FIT e regressioni finali | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013+issueSYNCOPE2013WithPriority+issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | PASS. 7 esecuzioni Failsafe, 0 failure, 0 errori, 0 skip. Quattro invocazioni SYNCOPE-2013 e tre regressioni. Checkstyle, Modernizer e RAT completati. Log `/tmp/syncope-r01-delete-final-fit.log`. |
| Verifica legale FIT | `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS. Log `/tmp/syncope-r01-delete-final-legal.log`. |
| Diff e provenienza | `git diff --check`, `git diff --cached --check`, `sha256sum -c /tmp/syncope-r01-delete-final-sources.sha256` e confronto ZIP del JAR, del WAR e della copia deployata | PASS. Sorgenti stabili durante il FIT, JAR ricompilato identico a quello incluso nel WAR e in Cargo. |

Il JAR starter deployato riporta `git.commit.id=1e2d76854bfe63c3c01bd1abcd9439b48d57a2a4`. SHA-256 di `PriorityPropagationTaskExecutor.class` sulla produzione di partenza `ba566dd82e5bd98141040184687479a394f290a831cd1b575da07b87630b5f88`, sulla correzione `c1a16834d2238495527b4bdf8c7f55d1d08a920133f744502e77949ee5115f29`. SHA-256 di `AbstractPropagationTaskExecutor.class` invariato, `7e5b93242fbdc0259f397218d03e50f0afd148c5152db03653b2cc4671cb7304`. Cargo è stato arrestato e le porte FIT sono libere.

HEAD invariato. Due file Java unstaged, comprese le modifiche locali della revisione precedente. Quattro documenti preesistenti in `.codex-context/` non tracciati. È stata aggiornata solo questa sezione del round. Nessuno staging, commit, cambio ref o scrittura remota.

#### Diff Java completo rispetto alla baseline 1e2d76854b

Include le modifiche locali iniziali della revisione asincrona. L’indice è vuoto.

```diff
diff --git a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
index fa6eff79c0..67614fb39c 100644
--- a/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
+++ b/core/provisioning-java/src/main/java/org/apache/syncope/core/provisioning/java/propagation/PriorityPropagationTaskExecutor.java
@@ -33 +32,0 @@ import org.apache.syncope.common.lib.types.ExecStatus;
-import org.apache.syncope.common.lib.types.ResourceOperation;
@@ -61,2 +60,3 @@ import org.springframework.core.task.AsyncTaskExecutor;
- * Tasks related to resources with NULL priority run after prioritized tasks. When the caller waits, tasks that may
- * write uidOnCreate run sequentially in the caller's thread before the other tasks run concurrently.
+ * Tasks related to resources with NULL priority run after prioritized tasks. Tasks whose provision configures
+ * uidOnCreate run sequentially in the caller's thread, regardless of nullPriorityAsync. The remaining tasks
+ * run concurrently afterwards.
@@ -201,3 +201,2 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-            if (!nullPriorityAsync) {
-                List<PropagationTaskInfo> uidOnCreateTasks = new ArrayList<>();
-                List<PropagationTaskInfo> remainingTasks = new ArrayList<>();
+            List<PropagationTaskInfo> uidOnCreateTasks = new ArrayList<>();
+            List<PropagationTaskInfo> remainingTasks = new ArrayList<>();
@@ -205,23 +204,20 @@ public class PriorityPropagationTaskExecutor extends AbstractPropagationTaskExec
-                concurrentTasks.forEach(taskInfo -> {
-                    if ((taskInfo.getOperation() == ResourceOperation.CREATE
-                            || taskInfo.getOperation() == ResourceOperation.UPDATE)
-                            && taskInfo.getResource().getProvisionByAnyType(taskInfo.getAnyType())
-                            .filter(provision -> StringUtils.isNotBlank(provision.getUidOnCreate()))
-                            .isPresent()) {
-                        uidOnCreateTasks.add(taskInfo);
-                    } else {
-                        remainingTasks.add(taskInfo);
-                    }
-                });
-
-                uidOnCreateTasks.forEach(taskInfo -> {
-                    try {
-                        newPropagationTaskCallable(taskInfo, reporter, executor).call();
-                    } catch (Exception e) {
-                        LOG.error("Unexpected exception", e);
-                        reporter.onSuccessOrNonPriorityResourceFailures(
-                                taskInfo, ExecStatus.FAILURE, e.getMessage(), null, null, null);
-                    }
-                });
-                concurrentTasks = remainingTasks;
-            }
+            concurrentTasks.forEach(taskInfo -> {
+                if (taskInfo.getResource().getProvisionByAnyType(taskInfo.getAnyType())
+                        .filter(provision -> StringUtils.isNotBlank(provision.getUidOnCreate()))
+                        .isPresent()) {
+                    uidOnCreateTasks.add(taskInfo);
+                } else {
+                    remainingTasks.add(taskInfo);
+                }
+            });
+
+            uidOnCreateTasks.forEach(taskInfo -> {
+                try {
+                    newPropagationTaskCallable(taskInfo, reporter, executor).call();
+                } catch (Exception e) {
+                    LOG.error("Unexpected exception", e);
+                    reporter.onSuccessOrNonPriorityResourceFailures(
+                            taskInfo, ExecStatus.FAILURE, e.getMessage(), null, null, null);
+                }
+            });
+            concurrentTasks = remainingTasks;
diff --git a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
index 6fcc696b77..b88c977e25 100644
--- a/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
+++ b/fit/core-reference/src/test/java/org/apache/syncope/fit/core/UserIssuesITCase.java
@@ -110,0 +111 @@ import org.apache.syncope.common.rest.api.RESTHeaders;
+import org.apache.syncope.common.rest.api.batch.BatchResponseItem;
@@ -125,0 +127,2 @@ import org.junit.jupiter.api.Test;
+import org.junit.jupiter.params.ParameterizedTest;
+import org.junit.jupiter.params.provider.ValueSource;
@@ -2089,2 +2092,3 @@ public class UserIssuesITCase extends AbstractITCase {
-    @Test
-    public void issueSYNCOPE2013() {
+    @ParameterizedTest
+    @ValueSource(booleans = { false, true })
+    public void issueSYNCOPE2013(final boolean nullPriorityAsync) throws IOException {
@@ -2151 +2155,13 @@ public class UserIssuesITCase extends AbstractITCase {
-            ProvisioningResult<UserTO> result = createUser(userCR);
+            UserService userService = USER_SERVICE;
+            ProvisioningResult<UserTO> result;
+            if (nullPriorityAsync) {
+                SyncopeClient asyncClient = CLIENT_FACTORY.create(ADMIN_UNAME, ADMIN_PWD);
+                userService = SyncopeClient.nullPriorityAsync(
+                        asyncClient.getService(UserService.class), true);
+                try (Response response = userService.create(userCR)) {
+                    result = response.readEntity(new GenericType<>() {
+                    });
+                }
+            } else {
+                result = createUser(userCR);
+            }
@@ -2177,0 +2194,20 @@ public class UserIssuesITCase extends AbstractITCase {
+
+            List<BatchResponseItem> deleted;
+            try (Response response = userService.deassociate(new ResourceDR.Builder()
+                    .key(userKey)
+                    .action(ResourceDeassociationAction.DEPROVISION)
+                    .resources(schemaByResource.keySet())
+                    .build())) {
+                deleted = parseBatchResponse(response);
+            }
+            assertEquals(3, deleted.size());
+            assertEquals(schemaByResource.keySet(), deleted.stream()
+                    .map(item -> item.getHeaders().get(RESTHeaders.RESOURCE_KEY).getFirst())
+                    .collect(Collectors.toSet()));
+            deleted.forEach(item -> assertEquals(ExecStatus.SUCCESS.getHttpStatus(), item.getStatus(),
+                    () -> "DELETE on " + item.getHeaders().get(RESTHeaders.RESOURCE_KEY).getFirst()));
+
+            UserTO deprovisioned = USER_SERVICE.read(userKey);
+            assertEquals(userKey, deprovisioned.getKey());
+            schemaByResource.values().forEach(schema ->
+                    assertTrue(deprovisioned.getPlainAttr(schema).isEmpty(), schema));
@@ -2183,2 +2219,3 @@ public class UserIssuesITCase extends AbstractITCase {
-    @Test
-    public void issueSYNCOPE2013WithPriority() {
+    @ParameterizedTest
+    @ValueSource(booleans = { false, true })
+    public void issueSYNCOPE2013WithPriority(final boolean nullPriorityAsync) throws IOException {
@@ -2279,0 +2317,24 @@ public class UserIssuesITCase extends AbstractITCase {
+
+            UserService userService = nullPriorityAsync
+                    ? SyncopeClient.nullPriorityAsync(
+                            CLIENT_FACTORY.create(ADMIN_UNAME, ADMIN_PWD).getService(UserService.class), true)
+                    : USER_SERVICE;
+            List<BatchResponseItem> deleted;
+            try (Response response = userService.deassociate(new ResourceDR.Builder()
+                    .key(userKey)
+                    .action(ResourceDeassociationAction.DEPROVISION)
+                    .resources(schemaByResource.keySet())
+                    .build())) {
+                deleted = parseBatchResponse(response);
+            }
+            assertEquals(3, deleted.size());
+            assertEquals(schemaByResource.keySet(), deleted.stream()
+                    .map(item -> item.getHeaders().get(RESTHeaders.RESOURCE_KEY).getFirst())
+                    .collect(Collectors.toSet()));
+            deleted.forEach(item -> assertEquals(ExecStatus.SUCCESS.getHttpStatus(), item.getStatus(),
+                    () -> "DELETE on " + item.getHeaders().get(RESTHeaders.RESOURCE_KEY).getFirst()));
+
+            UserTO deprovisioned = USER_SERVICE.read(userKey);
+            assertEquals(userKey, deprovisioned.getKey());
+            schemaByResource.values().forEach(schema ->
+                    assertTrue(deprovisioned.getPlainAttr(schema).isEmpty(), schema));
```

### Consolidamento del FIT SYNCOPE-2013

Su `SYNCOPE-2013` a `cc9b361ea21dec41d771b8500424e27053e2b848`, i due metodi sono stati consolidati in `issueSYNCOPE2013(Integer, boolean)`. Le quattro righe di `@CsvSource` incrociano la priorità REST null o 0 con il valore dell’header asincrono. Setup, CREATE, DEPROVISION, assert UID e cleanup sono condivisi. Il client dedicato viene usato anche per la CREATE del caso misto con header true. Restano il ripristino delle fixture e il reset della priorità REST prima della sola cancellazione di teardown, per i casi con priorità configurata. Un metodo di test rimosso, nessun helper o dipendenza introdotto. Le modifiche locali preesistenti all’executor e ai file della guida sono state preservate.

| Comando | Esito |
| --- | --- |
| `mvn -o -B -ntp -pl fit/core-reference -am -Pall -DskipTests -Dmaven.build.cache.enabled=false package install:install` | PASS, artefatti ricostruiti. Log `/tmp/syncope-r01-merged-build.log`. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false verify '-Dit.test=UserIssuesITCase#issueSYNCOPE2013+issueSYNCOPE1809+issueSYNCOPE2006,UserITCase#async'` | NOT RUN per Failsafe. Cargo non ha potuto avviare il proprio Tomcat perché la porta 9080 è già occupata. Interrotto il solo Maven avviato in questa sessione. Log `/tmp/syncope-r01-merged-fit.log` e `fit/core-reference/target/log/cargo.log`. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false test-compile checkstyle:check modernizer:modernizer apache-rat:check` | PASS. Log `/tmp/syncope-r01-merged-quality.log`. |
| `mvn -o -B -ntp -f fit/core-reference/pom.xml -Dmaven.build.cache.enabled=false tools:verify-legal-files` | PASS. Log `/tmp/syncope-r01-merged-legal.log`. |
| `git diff --check`, `git diff --cached --check` | PASS. |

La verifica runtime resta da eseguire quando la porta 9080 è libera. HEAD invariato, un solo sorgente di test modificato in questa ripresa, nessuna scrittura Git o remota.

# Apache Syncope Overlay — istruzioni tecniche comuni (V8)

<!--
Modello da adottare come AGENTS.md alla radice di ciascun overlay Apache Syncope.
Integra, senza sostituire, l'AGENTS.md globale di Codex.
Derivato dalle linee guida TeleFarmaMed v4 (2026-11-07) limitatamente ai principi
trasferibili e da riferimenti upstream Syncope verificati.
V2 (2026-11-11): aggiunge la qualificazione del gate Checkstyle upstream.
V3 (2026-11-12): specifica il riuso dei Service REST nei FIT.
V4 (2026-11-12): punta ai file upstream sul ramo di versione invece che a
commit fissi; la revisione esatta è una verifica del progetto/round.
V5 (2026-11-12): rende esplicita la strategia dei test e il riuso delle classi
esistenti, distinguendo test unitari, FIT e qualificazione ambientale.
V6 (2026-11-12): richiede una valutazione esplicita prima di introdurre bean,
helper e registrazioni monouso, con attenzione ai controlli di autorizzazione.
V7 (2026-11-13): rafforza il riuso di tipi e dipendenze specifiche, evita
operazioni ridondanti, preserva la semantica esistente e precisa gli assert
su esiti reali e parziali, mantenendo semplice l'infrastruttura di test.
V8 (2026-11-13): privilegia la prima prova significativa e proporzionata,
con particolare attenzione a misurazioni mirate e sistemi AD/LDAP di test.
Aggiornamento del 2026-12-08: precisa copertura del caso d'uso, strategia
unit test/FIT e gestione delle verifiche obbligatorie non eseguibili.
Questo modello non attesta la sua adozione in alcun repository né test eseguiti.
-->

## Ambito e fonti

- Applicare queste istruzioni a tutti gli overlay Apache Syncope, rispettando prima le decisioni specifiche approvate nel `PROJECT_CONTEXT.md` e nel round corrente. In presenza di conflitto materiale, fermarsi e chiedere una decisione; non inventare una deroga.
- Il workflow Browser → Codex → review indipendente, le autorizzazioni, il self-review e il simplicity pass sono già disciplinati dall'`AGENTS.md` globale. Il round approvato è il piano operativo: non crearne un secondo.
- Individuare la versione **effettivamente risolta** di Syncope dai POM e dalle dipendenze, non dal solo nome del branch. Se è uno `SNAPSHOT`, non equipararlo automaticamente al tag di rilascio; dichiarare ciò che non è verificabile.
- Per ogni API o convenzione decisiva leggere prima il codice del prodotto della versione pertinente, quindi l'overlay corrente. Un altro overlay Tirasa è un esempio da valutare, non una fonte normativa: per riusarlo verificarne commit, file, registrazione, comportamento e compatibilità.
- I link a Syncope in questo documento sono **puntatori ai file** del ramo `4_1_X`, utili alla consultazione. Non fissano il codice che un overlay usa: aprire l'equivalente nel tag o nella revisione risolta del proprio progetto. Il commit di riferimento, quando necessario per riproducibilità, va riportato nel `PROJECT_CONTEXT.md` o nel round con il percorso del file, non codificato in questa guida comune.

## 1. Scegliere l'extension point esistente

- Prima di aggiungere una classe o un servizio, identificare il percorso nativo che già realizza la funzionalità: REST/service → Logic → workflow/provisioning → DAO/connector, nei layer effettivamente presenti nel progetto.
- Se il requisito rientra in un hook/azione/manager/delegate nativo, usare o specializzare quel punto. Non introdurre un secondo motore, una Logic parallela, un dispatcher, un registry o un servizio generico per una sola variante funzionale.
- Non bypassare autorizzazione, validazione, workflow, pianificazione della propagazione o audit esistenti chiamando direttamente un layer inferiore per comodità.
- Quando si estende una funzionalità, verificare **anche la registrazione** (Spring, auto-configuration, BPMN, REST, console/enduser) e il ciclo di vita. Una classe che compila ma non viene realmente invocata non completa il round.
- Quando il dominio è noto e circoscritto, **preferire i tipi specifici già disponibili**: per operazioni esclusivamente su utenti, ad esempio, valutare `UserDAO` prima di introdurre una catena generica basata su `AnyUtilsFactory` e `AnyDAO`. La generalizzazione deve rispondere a casi realmente richiesti, non a una futura estensibilità ipotetica.
- Prima di dichiarare o iniettare una nuova dipendenza, controllare se sia già disponibile nella gerarchia di classi o nel componente esistente. Condividere una dipendenza nella superclasse solo quando la responsabilità è effettivamente comune: non spostarla per ridurre artificialmente le dichiarazioni.

### 1.1. Nuovi bean, helper e componenti monouso: motivare la struttura

- **Prima di creare un bean Spring, una classe di supporto, un'interfaccia o una registrazione aggiuntiva**, cercare un componente esistente che possieda già la responsabilità e verificare se basti estenderlo con un metodo coeso. Per logica usata in un solo punto, questa è la prima alternativa da valutare, non un obbligo di collocarla lì.
- Non introdurre automaticamente un bean dedicato a un unico predicato, controllo o metodo di utilità. Una nuova struttura è giustificata quando risponde a una **responsabilità distinta**, a un riuso concreto o a vincoli tecnici effettivi (injection, proxy/AOP, Spring Security, lifecycle, isolamento o testabilità) che l'alternativa locale non soddisfa adeguatamente.
- Mantenere i metodi `private` quando possibile. **Non allargare la superficie pubblica di una `Logic`** o modificare il contratto autorizzativo soltanto per eliminare un bean: la riduzione delle classi non è, da sola, una semplificazione.
- Con `@PreAuthorize` e altre espressioni Spring Security, confrontare l'invocazione di un bean esterno e l'eventuale uso del componente corrente considerando visibilità, proxy effettivo e confine di sicurezza. Non dare per scontato che un'espressione SpEL funzioni nel runtime solo perché compila o passa un unit test.
- Se si cambia il punto in cui viene valutato un predicato di sicurezza, **verificare attraverso il proxy Spring reale** gli accessi consentiti e negati, compresi i casi di identità/token che non devono qualificarsi. I soli controlli su tipo del token, principal e authority non dimostrano necessariamente quale provider abbia autenticato l'identità.
- Nelle Completion Notes motivare ogni nuova struttura non ovvia, indicando l'alternativa esistente esaminata e il motivo concreto per cui non è stata scelta; se l'eccezione non è motivabile, preferire la soluzione che aggiunge meno struttura **senza indebolire sicurezza, coesione o verificabilità**.
- **La brevità non è una metrica di qualità**: non comprimere il codice o creare indirezioni difficili da seguire per risparmiare righe. Preferire un'implementazione esplicita, leggibile e con il minimo numero di responsabilità e strutture necessarie.

## 2. Rispettare responsabilità e moduli

- Collocare contratti/API condivise nel modulo previsto dal progetto, Logic e provisioning nel core appropriato, workflow nel relativo layer, console/enduser nei moduli UI; non spostare responsabilità per ridurre artificialmente il numero di file.
- Prima di modificare propagation, pull o push, identificare il relativo extension point e le `Actions`/configurazioni già collegate. Non duplicare la selezione delle risorse, la gestione degli esiti o la pianificazione dei task già offerte dal prodotto.
- Prima di introdurre job o task delegate, cercare il corrispondente contratto Syncope e le convenzioni di registrazione/configurazione della versione corrente. Non creare scheduler, thread o code applicative se il sistema di task esistente soddisfa il requisito.
- Per le estensioni console/enduser, seguire il meccanismo di registrazione e le autorizzazioni dell'interfaccia esistente; non aggirare le API applicative attraverso accessi diretti ai DAO.
- In una correzione puntuale preservare contratti/API, query, filtri, ordinamento, paginazione, configurazioni e comportamenti non interessati dal requisito. Ogni cambiamento intenzionale di tale semantica richiede uno scope approvato; non includerlo incidentalmente nel correttivo.

## 3. Workflow Flowable: verificare versione, bean e BPMN

- In un overlay con Flowable, distinguere Logic applicativa, adapter workflow, service task e definizione BPMN. Conservare i confini e le transizioni esistenti; non spostare l'orchestrazione nel livello HTTP.
- **Esempio verificato, Syncope 4.1.4:** `FlowableServiceTask` offre `execute(...)` transazionale e l'hook `protected doExecute(DelegateExecution)`. Quando il servizio richiesto è un task di quella gerarchia, valutare la specializzazione di questa classe, il bean effettivo e il relativo `flowable:delegateExpression` invece di introdurre un `JavaDelegate`-wrapper. La scelta non è automaticamente valida per Syncope 2.x/3.x o per ogni tipo di task.
- Per informazioni che devono attraversare fasi di processo, preferire variabili del processo e dati disponibili nel workflow. Non introdurre `ThreadLocal` applicativi o stato mutabile in bean singleton per comunicare implicitamente origine e fase delle operazioni.
- Non duplicare bean nativi soltanto per collocarli in un nuovo contesto Spring; prima accertare quali bean sono già disponibili e come vengono risolti.

## 4. Persistenza e transazioni: non ricostruire il prodotto

- Usare i DAO e gli entry point Syncope previsti per il caso concreto. Non introdurre accesso diretto a `EntityManager`, query SQL, lock o DAO-proxy per rifare una funzione già disponibile nell'API. Un'estensione persistente realmente necessaria va motivata nel round e confrontata con le convenzioni del progetto.
- **Non ripetere letture DB, chiamate REST o recuperi di entità** se un risultato già ottenuto contiene le informazioni necessarie e ancora valide; riutilizzare anche chiavi e dati restituiti da operazioni di creazione o preparazione dei test. Un nuovo caricamento è corretto quando serve davvero per stato aggiornato, confini transazionali, consistenza o concorrenza: verificarne la necessità, non eliminarlo automaticamente.
- Prima di aggiungere o modificare `@Transactional`, `TransactionTemplate`, livelli di isolamento o lock, ricostruire la catena reale di chiamate e i confini transazionali upstream. Non aggiungere transazioni per precauzione generica.
- **Esempio verificato, Syncope 4.1.4:** `FlowableServiceTask.execute(...)`, la base dell'adapter e il request handler includono confini transazionali propri. Non dedurre da ciò che tutte le invocazioni tra bean condividano automaticamente la medesima transazione.
- Se servono un nuovo confine transazionale o una strategia di concorrenza non già approvati, portare esigenza, alternative e prova riproducibile al responsabile prima dell'implementazione.

## 5. Configurazione, logging ed eccezioni

- Prima di cambiare `MasterContent`, configurazioni Spring, profili o fixture, verificare meccanismo di caricamento, precedenza e distinzione test/produzione. Non introdurre nuove proprietà o duplicati di configurazione senza esigenza attuale.
- Preservare i log esistenti fuori dal perimetro esplicito del round. Nei nuovi percorsi usare livelli coerenti con il progetto e non esporre token, password, URL d'invito completi, payload o dati personali superflui.
- Usare i tipi di eccezione previsti **dal layer e dalla versione upstream**, preservando la causa e la semantica REST. Non catturare genericamente ogni eccezione, classificare gli errori in base al testo dei messaggi o creare un mapper parallelo senza una necessità approvata.
- **Esempio verificato, Syncope 4.1.4:** nei task Flowable, `WorkflowException` con causa `IllegalArgumentException` segue il mapper REST nativo verso `ClientExceptionType.Workflow` e HTTP 400. Non generalizzare quel codice HTTP a errori di sicurezza, altre eccezioni o altre release.
- Per OpenAPI, documentare status e body effettivi: una risposta HTTP 204 non ha un body da esemplificare. Non ampliare privilegi/entitlement per far passare un nuovo endpoint.

## 6. Test e verifica comportamentale

- Esercitare il percorso reale modificato, non solo un metodo interno isolato: hook registrato, bean invocato, effetti di workflow/provisioning e risposta API quando applicabili.
- Testare successi, rifiuti credibili, assenza di transizioni indesiderate e rollback/concorrenza se richiesti dal comportamento. Non indebolire gli assert accettando qualunque `4xx`/`5xx`.
- Riutilizzare fixture, meccanismi di polling con timeout, cleanup e API pubbliche già presenti; non aggiungere container, framework di test, helper di produzione o `sleep` arbitrari senza una necessità dimostrata.
- Prima di eseguire FIT o test con servizi esterni, verificare isolamento, dati e autorizzazioni del round. Distinguere esplicitamente test presenti nel codice, test realmente eseguiti, test falliti e verifiche ancora pendenti.
- La scelta tra unit test, FIT e qualificazione su ambiente esterno segue la sezione 6.3: un build riuscito non dimostra, da solo, la copertura del requisito modificato.
- Per prove circoscritte, inclusi confronti prestazionali, partire dai `Service` REST, dai test e dagli strumenti già disponibili. Distinguere tempi HTTP ed esito end-to-end (task e propagazioni); realizzare la prima misura significativa non appena soddisfatti i prerequisiti indispensabili. Benchmark Java dedicati, harness, configurazioni e attestazioni generalizzate richiedono una necessità concreta nel round. L'HTTP a basso livello resta ammesso per tempi o aspetti di protocollo non osservabili tramite i `Service`, secondo la sezione 6.2.
- Nelle prove con AD/LDAP limitare preflight e verifiche a risorse, identità, `PropagationActions` e rischi effettivamente coinvolti. Problemi reali su DN, mapping, autorizzazioni o effetti non reversibili richiedono protezioni adeguate e possono impedire la prova: il principio di semplicità non autorizza a ignorarli. Non estendere automaticamente i controlli a tutte le Actions o risorse estranee allo scenario.

### 6.1. Checkstyle upstream: configurazione e gate

- Per ogni modifica a sorgenti Java, individuare il `maven-checkstyle-plugin` **effettivamente configurato** nell'overlay (POM, parent risolti, profili Maven e CI). Verificare che il controllo sia attivo e che analizzi il codice modificato, inclusi i test dove previsti. Le regole dell'`AGENTS.md` globale rendono obbligatorio il gate applicabile; questa sezione ne precisa il riferimento Syncope.
- **Esempio esaminato su Apache Syncope 4.1.4:** il [POM upstream](https://github.com/apache/syncope/blob/4_1_X/pom.xml) configura `org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0`, con `configLocation` = `${rootpom.basedir}/src/main/resources/org/apache/syncope/checkstyle.xml` e `includeTestSourceDirectory=true`. L'esecuzione `checkstyle-check` richiama il goal `check` nella fase `verify`. È una **configurazione Checkstyle XML**, non un profilo Maven chiamato `checkstyle`. Verificare la configurazione del branch/versione effettiva prima di assumerla valida.
- Nel relativo [file Checkstyle](https://github.com/apache/syncope/blob/4_1_X/src/main/resources/org/apache/syncope/checkstyle.xml), tra le regole esaminate in 4.1.4 vi sono `LineLength` (120 caratteri per le estensioni Java/XML, con esclusione delle righe `import`), `AvoidStarImport`, `RedundantImport`, `UnusedImports`, `ImportOrder` (ordinamento degli import statici), controlli su nomi e spaziatura. Il file del ramo può evolvere: la fonte applicabile resta l'XML effettivamente risolto dal progetto. Non rendere obbligatorie regole commentate o assenti.
- **Attenzione ai profili:** nel POM upstream 4.1.4 il profilo Maven `-PskipTests` imposta `checkstyle.skip=true` e disattiva l'esecuzione associata a `verify`. Un build `SUCCESS` ottenuto con quel profilo **non certifica** Checkstyle, anche se compila. Non usarlo come prova del gate.
- Dopo aver verificato la configurazione effettiva, per un overlay Maven in cui il plugin è disponibile, il controllo mirato può essere avviato dalla radice con:

  ```bash
  mvn -B -ntp -Dcheckstyle.skip=false checkstyle:check
  ```

  Per una selezione di moduli supportata dall'overlay, usare `-pl <moduli> -am` soltanto dopo averne controllato l'effettivo perimetro. Non forzare una build `verify` che avvierebbe servizi o FIT in violazione della responsabilità dell'operatore.
- Se l'overlay disabilita Checkstyle per impostazione locale, o se il file di configurazione upstream non è risolvibile dall'overlay, **non** cambiare silenziosamente POM, plugin, soglie, esclusioni o XML. Verificare prima se è possibile eseguire il goal con la configurazione già disponibile; altrimenti dichiarare `NOT RUN`, causa e verifica mancante, e applicare la stop condition se il gate è obbligatorio. Non considerare `checkstyle.skip=true` un risultato `PASS`.
- Nelle Completion Notes riportare comando esatto, versione/configurazione realmente usate, moduli controllati e risultato `PASS`/`FAIL`/`NOT RUN`; distinguere violazioni introdotte dal round da violazioni preesistenti. Ripetere il controllo dopo le correzioni.
- Per versioni diverse da 4.1.4 (incluse 2.x, 3.x e snapshot 4.x), ricavare plugin, file XML, profili ed esecuzioni dal POM e dal codice upstream **della versione effettivamente risolta**. Non usare automaticamente il `master` di Syncope né presupporre che i valori sopra restino invariati.

### 6.2. Usare i Service REST esistenti nei FIT

- Quando l'endpoint sotto test è rappresentato da un'interfaccia REST `Service` già disponibile nell'overlay o nella versione pertinente di Syncope, invocare **quel Service tipizzato**. Non sostituirlo senza motivo con richieste HTTP costruite manualmente.
- Prima di creare nuovi client o proxy, esaminare la base FIT e le fixture dell'overlay: riutilizzare `Service`, client, autenticazione e setup condivisi già esistenti. Se serve un nuovo Service riutilizzato da più test, inizializzarlo nel setup appropriato (per esempio `@BeforeAll`), secondo le convenzioni locali.
- **Esempio verificato, Syncope 4.1.4:** `fit/core-reference/.../AbstractITCase.java` dichiara campi condivisi come `USER_SERVICE` e `USER_SELF_SERVICE` e li inizializza nel setup tramite `ADMIN_CLIENT.getService(...)`. Si tratta di campi `protected static`, **non** di costanti necessariamente `static final`: non imporre una forma incompatibile con l'inizializzazione runtime.
- Non istanziare ripetutamente `SyncopeClientFactoryBean`, ricreare client o chiamare `getService()` in ciascun metodo di test quando il medesimo proxy può essere predisposto e riutilizzato. Deroghe mirate sono ammesse per verificare identità, autorizzazioni o caratteristiche particolari del client e devono essere giustificate dal test.
- Usare il client appropriato allo scenario (`admin`, utente autenticato, self-service o anonimo) senza introdurre credenziali tecniche nelle prove di API pubbliche che non le richiedono. Non condividere fra test stato di autenticazione mutabile che comprometta isolamento e ripetibilità.
- Mantenere i test focalizzati sulle invocazioni del Service e sugli assert del comportamento richiesto, comprese risposte e intestazioni quando verificabili tramite il proxy. Usare HTTP a basso livello solo se manca un Service idoneo oppure il requisito riguarda aspetti del protocollo non osservabili tramite il proxy; motivare l'eccezione nel round o nel test.
- Nomi come `CITTADINO_SERVICE` e `CITTADINO_SELF_SERVICE` sono esempi specifici di un overlay; riprendere la convenzione di naming già adottata nel progetto, senza esportare quei nomi negli altri overlay.

### 6.3. Strategia dei test e riuso delle classi esistenti

**Prima di implementare** una modifica funzionale, individuare i comportamenti da provare e il livello di verifica necessario. Non presumere che gli unit test bastino sempre, né aggiungere FIT privi di valore rispetto a quelli esistenti.

**Scegliere il livello in base al rischio:**

- **Unit test:** necessari quando servono a dimostrare logica isolabile introdotta o corretta e casi difficili da riprodurre nei FIT (condizioni, trasformazioni, validazioni, eccezioni, fallimenti parziali, risposte vuote, limiti di algoritmi o paginazione, concorrenza deterministica). Non duplicare scenari già adeguatamente dimostrati dai FIT; restano obbligatorie le verifiche di sviluppo necessarie e quelle approvate nel round.
- **FIT:** prevedere almeno una verifica significativa del caso d'uso reale interessato se la correttezza dipende da integrazione tra componenti Syncope (registrazione di `LogicActions`, lifecycle Spring, REST `Service`, autorizzazioni, workflow, provisioning, persistenza, notifiche o transazioni) e tale comportamento non è già dimostrato da test adeguati. Non sostituirla con soli unit test. Rispettare disponibilità e autorizzazioni dell'ambiente; la presenza di un FIT da sola non prova che sia eseguibile o rappresentativo.
- **Unit test + FIT:** usare entrambi quando provano aspetti diversi: logica interna e contratto osservabile/configurazione essenziale. Se un FIT esistente esercita già il flusso reale, preferire aggiungere le asserzioni pertinenti a quel test anziché duplicare lo scenario in unit test. Non ripetere nei FIT tutte le combinazioni già coperte unitariamente.
- **Qualificazione ambientale:** separare i test locali/FIT dalle prove su sistemi esterni quando il comportamento dipende da connettori, dati, infrastrutture o configurazioni non rappresentati fedelmente. La prova va pianificata e autorizzata dall'operatore.

Applicare le regole globali sui test. Nei FIT, esercitare il caso d'uso reale tramite i `Service` tipizzati o i componenti nativi appropriati; riutilizzare le chiavi e gli oggetti restituiti dalle API (per esempio un `UserTO`), senza ricaricarli inutilmente.

**Prima di aggiungere una classe o un'infrastruttura di test:**

1. Cercare le classi che già verificano lo stesso componente, endpoint o comportamento e controllarne responsabilità e lifecycle.
2. Per i FIT leggere `AbstractITCase`, le basi specializzate e le fixture dell'overlay: client, `Service` tipizzati, autenticazione, cleanup e polling disponibili (si veda la sezione 6.2).
3. Preferire **nuovi metodi in classi esistenti**, purché siano coesi e mantengano isolamento e ripetibilità. Creare una classe nuova solo quando responsabilità, setup o isolamento lo richiedono; motivarlo nelle Completion Notes.
4. Non duplicare helper, fixture, container, configurazioni o dipendenze che il progetto già mette a disposizione.
5. Nei test preferire mock diretti delle dipendenze effettive; evitare mock profondi di factory/intermediari, matrici ripetitive e verifiche sull'ordine o numero delle invocazioni quando non costituiscono parte del contratto.

**Verificare il comportamento, non soltanto l'esecuzione:**

- Assert su effetti osservabili e pertinenti: risposta REST, autorizzazioni, stato persistito, task, propagazioni, notifiche e transizioni di workflow. La sola assenza di eccezioni non prova il requisito.
- Per report e risultati strutturati, verificare **la sezione e la categoria corrette**, incluse le assenze significative: trovare uno username in un punto qualunque dell'output non dimostra che sia classificato correttamente. Non vincolare i test a tutta la formattazione o a parser complessi se quella formattazione non è un contratto.
- Mantenere gli assert comprensibili senza dover leggere il metodo sotto test. Estrarre piccoli helper privati per asserzioni realmente ripetute; non introdurre test del solo testo dei log se il requisito non lo richiede.
- Per concorrenza, preferire interleaving deterministici negli unit test; usare concorrenza nei FIT solo se qualifica un rischio specifico del runtime. Per effetti asincroni, polling con timeout anziché `Thread.sleep` arbitrari.
- Non disabilitare test, indebolire assert o simulare successi per ottenere una build verde. Rispettare la separazione tra produzione e test/FIT prevista dall'`AGENTS.md` globale.
- Non esporre password, token, credenziali, payload sensibili o dati personali nei log e nei messaggi di assert.

**Nel round e nelle Completion Notes** distinguere comportamenti coperti da unit test, FIT e qualificazione ambientale; classi riusate e motivi delle eventuali nuove classi; comandi eseguiti, numero di test, risultati `PASS`/`FAIL`/`NOT RUN`, limiti e verifiche ancora necessarie prima della PR o del merge. Un `mvn clean verify` riuscito attesta solo che **le verifiche realmente eseguite** sono passate: non dimostra automaticamente che il nuovo requisito sia coperto.

**Stop condition:** un FIT necessario ma non eseguibile rimane `NOT RUN`. Se è un gate assegnato all'utente, indicare `PENDING USER VERIFICATION`; se è una verifica obbligatoria di sviluppo, applicare le stop condition globali senza dichiarare il round completato. Codex non avvia né riconfigura autonomamente ambienti, DB o servizi esterni. Se servono dipendenze, infrastrutture, credenziali o modifiche fuori scope, chiedere una decisione delimitata. Se un FIT non aggiunge una prova utile, motivarlo senza costruire test artificiali. L'indisponibilità dell'ambiente non dimostra che una verifica necessaria sia superflua.

### 6.4. Esiti reali, operazioni parziali e dry-run

- Quando un'elaborazione può produrre risultati diversi per ciascuna entità, distinguere **entità selezionate, operazioni pianificate/avviate, completate e fallite** nel codice, nei report e nei test pertinenti. Un job terminato senza eccezioni non implica che ogni elemento sia stato elaborato con successo.
- Non confondere **creazione di un task con esecuzione riuscita**, pianificazione della propagazione con propagazione completata, né accettazione di una notifica con sua consegna. Verificare l'effetto al livello che il requisito richiede e che l'ambiente consente realmente di osservare; dichiarare gli eventuali gate ancora pendenti.
- Per le operazioni con fallimenti parziali, registrare e rappresentare gli esiti secondo il contratto esistente senza trasformare eccezioni intercettate in falsi successi. Non presumere rollback o compensazioni che non siano dimostrati dal percorso transazionale effettivo.
- In modalità **dry-run**, mostrare chiaramente le operazioni che *verrebbero* eseguite, senza spacciarle per completate e senza produrre effetti applicativi su entità o sistemi destinatari. Eventuali eccezioni per audit/telemetria devono appartenere al contratto approvato.
- I test devono verificare le distinzioni pertinenti, inclusi risultati negativi, assenza di effetti indesiderati e messaggi/esiti strutturati quando fanno parte del contratto. Non duplicare tutti gli scenari nei FIT se la logica interna è già coperta dagli unit test, secondo la sezione 6.3.

## 7. Controllo finale specifico Syncope

- Nel diff cercare: extension point nativi ignorati, nuovi layer o classi di facciata, registrazioni mancanti, bean duplicati, transazioni/lock non motivati, stato fuori dal processo, accessi diretti alla persistenza, configurazioni speculative e test costruiti attorno all'implementazione anziché al requisito.
- Ogni nuova astrazione o infrastruttura deve avere un bisogno **attuale** e un vantaggio concreto rispetto a ciò che il prodotto offre già. Se il codice nativo è insufficiente, esporre evidenza e alternativa minima; non creare automaticamente una seconda architettura.
- Nel **final simplicity pass**, riesaminare esplicitamente ogni nuovo bean, helper, interfaccia e registrazione: è ancora necessario, oppure un componente esistente soddisfa il requisito con minore complessità complessiva? Non forzare la rimozione quando introduce rischi di autorizzazione, visibilità o lifecycle.
- Controllare anche accessi DB/REST ripetuti, tipi generici non necessari, dipendenze o stati duplicati, test più complessi del comportamento verificato e variazioni collaterali a filtri, ordinamenti e contratti. Semplificare solo quando si preservano comportamento, leggibilità e copertura.
- Nel resoconto del round indicare gli extension point esaminati e, soltanto per le scelte tecniche rilevanti, versione/commit e file upstream o overlay da cui deriva la soluzione. Non dichiarare un esempio verificato se è stato solo trovato per nome.

## File upstream da consultare nella versione Syncope pertinente

I link seguenti aprono **file precisi** nel ramo Apache Syncope `4_1_X` e consentono di seguirne l'evoluzione. Non sono permalink immutabili: prima di applicare un'API o una convenzione, verificare che quel file e quel comportamento corrispondano alla **versione realmente usata** dall'overlay. Per 2.x, 3.x e altre linee cercare il file equivalente; se non esiste, non forzare il pattern. Il round registra il riferimento `repository@revisione/percorso` effettivamente verificato.

- [POM upstream: configurazione plugin e profilo skipTests](https://github.com/apache/syncope/blob/4_1_X/pom.xml)
- [Configurazione Checkstyle upstream](https://github.com/apache/syncope/blob/4_1_X/src/main/resources/org/apache/syncope/checkstyle.xml)
- [FIT `AbstractITCase`: setup e Service condivisi](https://github.com/apache/syncope/blob/4_1_X/fit/core-reference/src/test/java/org/apache/syncope/fit/AbstractITCase.java)
- [`FlowableServiceTask`](https://github.com/apache/syncope/blob/4_1_X/ext/flowable/flowable-bpmn/src/main/java/org/apache/syncope/core/flowable/task/FlowableServiceTask.java)
- [`AbstractUserWorkflowAdapter`](https://github.com/apache/syncope/blob/4_1_X/core/workflow-java/src/main/java/org/apache/syncope/core/workflow/java/AbstractUserWorkflowAdapter.java)
- [`FlowableUserRequestHandler`](https://github.com/apache/syncope/blob/4_1_X/ext/flowable/flowable-bpmn/src/main/java/org/apache/syncope/core/flowable/impl/FlowableUserRequestHandler.java)
- [`RestServiceExceptionMapper`](https://github.com/apache/syncope/blob/4_1_X/core/idrepo/rest-cxf/src/main/java/org/apache/syncope/core/rest/cxf/RestServiceExceptionMapper.java) e [`ClientExceptionType`](https://github.com/apache/syncope/blob/4_1_X/common/idrepo/lib/src/main/java/org/apache/syncope/common/lib/types/ClientExceptionType.java)

**Confine esplicito:** nomi come `CittadinoLogic` e `TFMWorkflowContext`, divieti assoluti specifici e regole dettagliate sulla registrazione TeleFarmaMed appartengono al contesto di TeleFarmaMed, non a questo file universale. Le aree non ancora corroborate da esempi upstream/overlay restano istruzioni di verifica, non pattern dichiarati universali.

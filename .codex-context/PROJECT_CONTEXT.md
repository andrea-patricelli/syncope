Project Context
Document status
- Status: Draft — baseline del fork verificata; documento da validare con il product owner.
- Last verified: 2026-12-03.
- Maintainer: non ancora designato per questo contesto operativo.
- Repository and branch baseline: andrea-patricelli/syncope — SYNCOPE-2013, HEAD a8c11eeddfa3e7942e192248e786c09249160912, commit added IT test for SYNCOPE-2013 del 2026-12-03 10:49:38 UTC; versione Maven org.apache.syncope:syncope:4.1.5-SNAPSHOT.
- Il branch predefinito del fork è SYNCOPE-701; non è la baseline di questo progetto.
- Commit base comune con l'upstream: ee8345fc2bb32bdf820a21e00dc4e50f08b523aa.
- Upstream di confronto: apache/syncope — 4_1_X, HEAD 15d94e098e5dbe94ce8749015ac78e1d44ab0f29. Al controllo il confronto GitHub indica branch divergenti: fork avanti di 1 commit e indietro di 1, con merge-base ee8345fc2bb32bdf820a21e00dc4e50f08b523aa.
- Workflow: WORKFLOW_STANDARD_BROWSER_CODEX_V1_2.md, versione 1.2 del 2026-11-30.
- Template: Tirasapedia — PROJECT_CONTEXT.template.md, blob 55a56207967d01b37da09e336a5181c46154f953.
La baseline di lavoro è il fork andrea-patricelli/syncope, branch SYNCOPE-2013, alla revisione indicata. Non attesta lo stato del checkout locale o di un'installazione. Il repository apache/syncope è soltanto una fonte upstream di confronto in sola lettura; non è il repository di lavoro. I riferimenti al codice del progetto in questo documento puntano alla revisione del fork.
Project purpose
Apache Syncope è un prodotto open source, distribuito con licenza Apache 2.0, per la gestione delle identità digitali in ambito enterprise. L'Identity Management (IdM) mantiene e sincronizza identità e attributi tra repository interni ed esterni, tramite provisioning, riconciliazione, policy, workflow e amministrazione delegata. Il prodotto include anche Access Management (AM) e servizi di gateway/proxy.

Il progetto di lavoro riguarda Apache Syncope IdM nel fork personale andrea-patricelli/syncope, branch SYNCOPE-2013. Questo è il branch di riferimento dichiarato dal product owner anche per il prossimo lavoro. Il repository upstream apache/syncope è utilizzabile soltanto per confronti tecnici in lettura. AM, Web Access e SRA sono descritti per i loro confini e le dipendenze con IdM; il loro coinvolgimento in un'attività richiede lo scope del relativo round. La presenza di codice o test nel branch non autorizza da sola una modifica.

La baseline comprende il test FIT issueSYNCOPE2013() in UserIssuesITCase; il suo contenuto è una fonte per comprendere il comportamento già rappresentato nel branch, non un'attestazione che il test sia stato eseguito o superato. Architettura target, requisiti e criteri di accettazione ulteriori devono essere definiti nei round approvati.

Fonti: README, Reference Guide, test SYNCOPE-2013.
Source-of-truth hierarchy
Nel rispetto delle istruzioni esplicite del product owner, del workflow V1.2 e degli AGENTS.md applicabili, le fonti hanno i seguenti ruoli:
1. Questo Project Context, per architettura, vincoli e decisioni durevoli approvate.
2. Il documento del round approvato e selezionato dall'utente, per la modifica autorizzata entro tale architettura.
3. Build, configurazioni, test e sorgenti del fork andrea-patricelli/syncope alla revisione pertinente, per il comportamento effettivamente implementato e la baseline di lavoro.
4. Documentazione operativa e tecnica del fork, per comandi, configurazione e contratti documentati.
5. apache/syncope e altre fonti upstream, esclusivamente come riferimenti comparativi in sola lettura; non prevalgono sul codice del fork e la loro equivalenza deve essere verificata rispetto alla revisione effettivamente utilizzata.
Le istruzioni esplicite e gli AGENTS.md definiscono come lavorare; le istruzioni locali possono specializzare quelle globali. I risultati di verifica valgono soltanto per la revisione e l'ambiente cui si riferiscono. Una differenza tra codice e guida non prova che il codice sia corretto o approvato: rendere espliciti i conflitti materiali. Un prompt operativo seleziona il lavoro senza cambiare implicitamente le decisioni. Codex aggiorna il Project Context solo se previsto esplicitamente dal round con una deviazione approvata.
Repository structure
Path or module	Responsibility	Important boundaries
common/idrepo, common/idm, common/am	TO, request, tipi, interfacce REST (lib, rest-api)	Contratti condivisi, distinti dall'implementazione server.
common/keymaster	Contratti e client Keymaster	Discovery, configurazione e domini.
core/idrepo	Identity Repository: utenti, gruppi, Any Objects, realm, schema, ruoli, task	logic e rest-cxf; preservare i controlli di sicurezza.
core/idm	Connector, External Resource, reconciliation, remediation	logic e rest-cxf; integrazione con provisioning.
core/am	Configurazione e servizi di Access Management	logic e rest-cxf; distinto dall'esecuzione di CAS e gateway.
core/provisioning-api, core/provisioning-java	Manager, mapping, connector, binder, propagation, pull/push, job, audit e notifiche	Contratti vs implementazioni; separazione tra stato interno ed effetti esterni.
core/workflow-api, core/workflow-java	Adapter per il lifecycle interno delle identità	Workflow distinto dal provisioning esterno.
core/persistence-api, core/persistence-common, core/persistence-jpa, core/persistence-neo4j	Entità, DAO, ricerca, domini e backend di persistenza	Non accoppiare indebitamente i contratti a un backend; core/persistence-jpa-upgrader per upgrade JPA.
core/spring, core/starter, core/self-keymaster-starter, core/metrics-starter	Sicurezza, policy, task, registrazione, assemblaggio e osservabilità	Usare i meccanismi Spring e gli extension point esistenti.
client/idrepo, client/idm, client/am	Client Java REST, console Wicket, componenti End-user secondo i sotto-moduli	UI e Core comunicano via REST, non tramite DAO server.
wa, sra	Web Access (CAS) e Secure Remote Access (Spring Cloud Gateway)	Configurazione e integrazione tramite Core e Keymaster.
ext	flowable, saml2sp4ui, oidcc4ui, elasticsearch, opensearch, scimv2, openfga	Estensioni con dipendenze e registrazioni proprie; non tutte sono obbligatorie a runtime.
fit	Full Integration Tests: build-tools, persistence-embedded, core-reference, console-reference, enduser-reference, wa-reference	Riferimenti e fixture nativi per verifiche di integrazione.
archetype, standalone, docker, src	Generazione progetti, distribuzione standalone, immagini container, documentazione AsciiDoc e sito	Il packaging Docker è attivato con il profilo docker; non confondere sorgenti e output di build.


Fonti: POM root, Core, Common, Client, Ext, FIT.
Current architecture
- Core: espone servizi REST (Jakarta REST/CXF, JSON) e mantiene dati IdM e configurazione degli altri componenti. Il livello Service implementa il contratto REST; Logic orchestra operazioni, autorizzazioni e policy; provisioning gestisce rappresentazione interna ed effetti esterni; workflow gestisce il lifecycle interno; persistence espone entità, DAO e ricerca.
- Flusso rappresentativo: UserServiceImpl delega a UserLogicOp; UserLogic usa binder, autorizzazioni e provisioning. DefaultUserProvisioningManager.create invoca l'adapter workflow e poi costruisce ed esegue le attività di propagation tramite i componenti nativi. Non tutte le operazioni seguono lo stesso percorso né sono sincrone.
- Keymaster: discovery dei componenti, configurazione key/value e directory dei domini. Sono disponibili Self Keymaster (servizi REST del Core) e implementazione esterna basata su ZooKeeper.
- Admin UI / End-user UI: applicazioni Wicket per amministrazione e self-service, comunicano con Core tramite REST; lo stesso contratto è utilizzabile da client Java o HTTP di terze parti.
- WA / SRA: CAS per autenticazione e SSO; Spring Cloud Gateway per routing e protezione di applicazioni, integrabili con access manager esterni. Il Core offre configurazione centralizzata.
- Storage e deployment: persistenza interna JPA su DB relazionali, con backend Neo4j alternativo; gli Identity Store esterni sono integrati tramite ConnId. Distribuzioni e profili del branch includono archetype, standalone e Docker. La topologia effettiva del deployment locale non è nota.
Fonti: Architecture, Core architecture, UserServiceImpl, UserLogic, DefaultUserProvisioningManager.
Approved technologies
La tabella registra la baseline nativa esistente, non una nuova approvazione di tutte le tecnologie o di tutti i backend. Le versioni sono dichiarate nel POM del fork, non ricavate da un effective POM o da un dependency tree del checkout locale.
Area	Approved choice	Constraints
Linguaggio	Java 21	targetJdk ed Enforcer; JDK 27 compare nella matrice CI, senza costituire una nuova baseline.
Build	Maven multi-modulo	Minimo 3.9.5 (Enforcer); CI esaminata: 3.9.6.
Framework	Spring Boot 3.5.16; Spring Security e transazioni Spring	Preservare configurazione e confini nativi.
REST	Jakarta REST, Apache CXF 4.1.9	Contratti esistenti e payload JSON.
Persistenza	Jakarta Persistence, Apache OpenJPA 4.1.1	PostgreSQL, MariaDB, MySQL e Oracle documentati come supportati.
Backend alternativo	Neo4j (immagine di test 5.26)	Presente e testato nella baseline del fork; documentato come non stabile per produzione.
Provisioning	ConnId 1.6.2.0-SNAPSHOT	Dipendenza snapshot dichiarata nel POM: verificare la disponibilità dell'artefatto risolto; non sostituirla autonomamente con una release.
Workflow	Adapter Java; Flowable 7.2.0 come estensione	flowable-old.version=6.8.1 è una proprietà separata; non assumerla come versione runtime.
UI	Apache Wicket 10.12.0	Riuso dei componenti UI nativi.
Access Management / gateway	Apereo CAS 7.3.8.3; Spring Cloud Gateway 4.3.5	Versioni da verificare nei moduli e dipendenze realmente coinvolti.
Ricerca ed estensioni	Elasticsearch 9.3.8; OpenSearch 3.10.1 (client Java 3.11.0); SCIM, OpenFGA, SAML2 e OIDC	Opzionali, non prerequisiti universali.
Service discovery	Self Keymaster o ZooKeeper 3.9.7	Secondo la topologia del deployment.
Container applicativi	Tomcat 10.1.62, Payara 6.2025.11, WildFly 42.0.0.Final	Versioni POM; verificare il profilo runtime interessato.
Test	JUnit Jupiter, Surefire/Failsafe 3.6.1, Cargo, Testcontainers 2.0.5	Usare le fixture native e i servizi richiesti dal profilo.


Tecnologie non elencate non sono automaticamente approvate. Nuove dipendenze, framework, backend o altri cambiamenti tecnologici materiali richiedono approvazione nel round. Fonti: POM root, System Requirements, Cross Checks, FIT POM.
Domain model and invariants
- Domain è il confine di multitenancy: i dati dei diversi tenant sono separati nello storage; Master ospita anche la configurazione dei domini aggiuntivi. Realm è invece un albero di amministrazione/sicurezza interno al dominio, con root / e identificazione tramite percorso.
- User, Group e Any Object hanno contratti distinti. Gli attributi rispettano schema, Any Type, Any Type Class e classi ausiliarie. Membership e Relationship non sono intercambiabili.
- Il workflow definisce stati e transizioni del lifecycle interno; il provisioning sincronizza lo stato interno e quello delle risorse esterne secondo mapping, capability e policy. Non confondere associazione a una risorsa, account esterno ed esito della propagation.
- Gli entitlement definiscono operazioni; i role associano entitlement e realm. Manager e deleghe possono introdurre ulteriori percorsi autorizzativi nativi: non ridurre l'intero modello a un semplice controllo di appartenenza al realm.
Fonti: Domains, Realms, Identities, Entitlements, Roles, Workflow, Provisioning.
Public interfaces and persisted data
- Le interfacce REST pubbliche si trovano nei moduli common/*/rest-api, i DTO e le request nei rispettivi lib; implementazioni server in core/*/rest-cxf. Preservare payload, semantica, codici di risposta e compatibilità documentata. Il deployment espone la specifica OpenAPI in /syncope/rest/openapi.json secondo la guida; il path effettivo dipende dal deployment.
- Le entità, i DAO e i contratti di ricerca appartengono a core/persistence-api; la persistenza effettiva a persistence-jpa o persistence-neo4j. Preservare chiavi, schema, relazioni, isolamento dei domini e vincoli dei backend coinvolti. persistence-jpa-upgrader è il modulo di riferimento per upgrade JPA: eventuali variazioni persistenti richiedono valutazione esplicita di migrazione e compatibilità.
- Le proprietà e i profili Spring Boot, i parametri gestiti da Keymaster, i contratti di extension point e le configurazioni di mapping sono parte dei contratti operativi esistenti: non cambiarne il significato o i default senza requisiti approvati.
Fonti: Core REST usage, Common POM, Core POM, Internal Storage, Architecture.
Security and privacy constraints
- Spring Security applica autenticazione e autorizzazione nel Core; la guida documenta HTTP Basic e token JWT Bearer, MFA e categorie distinte di endpoint anonimi, self-service e amministrativi. Preservare la distinzione tra autenticazione, entitlement e autorizzazione sull'entità/dominio/realm effettivi.
- UserLogic e RealmLogic mostrano controlli specifici di autorizzazione e scoping. Una singola @PreAuthorize o un filtro UI non sostituisce le verifiche di accesso del server. I test negativi devono coprire i confini coinvolti, incluse letture e ricerche.
- La guida documenta, dalla 4.1.2, risposte di autenticazione generiche per default, configurabili tramite security.authenticationError.*: non reintrodurre esposizione involontaria delle cause di errore.
- Non divulgare segreti, credenziali, token, password o dati personali nei prompt, log, report e diff. Usare dati sintetici e redazione delle evidenze; preservare policy, validazione, audit e trattamento nativo dei dati sensibili. Nessuna prova su ambienti condivisi o di produzione è implicitamente autorizzata.
Fonti: REST Authentication and Authorization, Entitlements, Roles, UserLogic, RealmLogic, Audit; workflow V1.2 §§ 7–9.
Transaction, concurrency, and recovery guarantees
- Rispettare i confini transazionali Spring e il dominio corrente. Esempio verificato: l'overload di DefaultUserProvisioningManager.create con gestione esplicita delle risorse usa REQUIRES_NEW, invoca il workflow, costruisce le propagation task ed espone i relativi stati. Non dedurre atomicità distribuita tra storage interno e connettori.
- Le operazioni REST interessate usano ETag basato sull'ultima modifica e checkETag (es. AbstractAnyService, UserServiceImpl). Preservare la semantica di concorrenza esistente; non attribuire questa garanzia a endpoint che non la implementano.
- In deployment JPA multi-Core la guida richiede una configurazione adeguata di persistence.remoteCommitProvider per sincronizzare le cache OpenJPA. Il default sjvm è per singola JVM, non una garanzia di consistenza tra istanze.
- Recovery e riconciliazione devono rispettare gli stati di esecuzione e i meccanismi nativi del provisioning. Non è documentata qui una garanzia universale di exactly-once, idempotenza, retry, rollback esterno o restart: verificare il percorso concreto e preservarne il contratto. Nessuna strategia di backup/recovery specifica del deployment locale è stata concordata.
Fonti: Provisioning manager, AbstractAnyService, AbstractService, UserServiceImpl, High-Availability, Provisioning.
Protocol and external-system constraints
- Il Core usa REST/JSON; il contratto HTTP e la specifica OpenAPI della versione effettiva sono il riferimento per interoperabilità. WA/SRA e le estensioni utilizzano protocolli e integrazioni standard pertinenti (tra cui OIDC, SAML2, SCIM); non dedurre configurazione o conformità di uno specifico deployment dalla presenza dei moduli.
- ConnId distingue Connector Bundle (implementazione dell'integrazione), Connector Instance (configurazione/capability) ed External Resource (uso del connector e mapping). Le capability condizionano le operazioni realmente eseguibili.
- Pull/Live Sync e propagation/push operano nelle rispettive direzioni; mapping, policy e configurazione determinano la fonte autorevole per gli attributi. Non presumere che Syncope sia sempre master di tutti i dati o che il successo interno equivalga al successo esterno.
- Preservare errori e stati di provisioning/riconciliazione. Garanzie di disponibilità, ordinamento, retry e idempotenza dipendono da connettore, operazione e sistema esterno; non generalizzarle senza verifica. Usare solo servizi di test autorizzati.
Fonti: External Resources, Provisioning, Architecture, Core REST usage, Ext POM.
Logging and observability conventions
- Usare il logging nativo SLF4J (es. Logger / LoggerFactory in AbstractService); mantenere livelli e configurazione esistenti. La guida documenta configurazione runtime dei livelli tramite Spring Boot Actuator e Console.
- Non scrivere nei log credenziali, token, password o payload sensibili; redigere anche log e report di verifica. Non trasformare log diagnostici in un canale alternativo di esposizione dei dati.
- Distinguere log tecnici e audit applicativo: gli eventi di audit sono persistiti per default in AuditEvent; AuditEventProcessor permette elaborazioni alternative. Preservare il comportamento di audit pertinente alla modifica.
- Actuator espone, se configurati, endpoint HTTP/JMX, inclusi health e info; la guida indica health per readiness/liveness. Le metriche del Core sono abilitabili mediante syncope-core-metrics-starter; quelle WA tramite supporto CAS. Non presumere che metriche, exporter o endpoint siano abilitati nel deployment locale.
Fonti: AbstractService, Loggers, Audit, Actuator, Metrics.
Development conventions
- Seguire WORKFLOW_STANDARD_BROWSER_CODEX_V1_2.md e gli AGENTS.md applicabili; il contesto non sostituisce le istruzioni globali o locali.
- Browser: pianificazione e review indipendente in sola lettura. Codex: implementazione locale soltanto entro un round approvato, previa verifica di branch, HEAD, working tree e istruzioni, preservando modifiche preesistenti. Nessuna implementazione è autorizzata da questo contesto.
- Riusare API/Service, Logic, binder, DAO, provisioning manager, workflow adapter, registrazioni ed extension point pertinenti; mantenere i confini dei moduli. Preferire il cambiamento minimo completo, senza nuove astrazioni o dipendenze speculative.
- Applicare le convenzioni Java, Checkstyle, Modernizer, RAT e verifiche legali native. Preservare intestazioni di licenza; non modificare output generati o file estranei al lavoro per ottenere un diff più uniforme.
- Riusare test, fixture e configurazioni native: fit/core-reference/.../fit/AbstractITCase.java per test REST/JUnit Spring e client dei servizi; fit/core-reference/.../fit/core/ per IT di dominio, sicurezza, propagation, pull/push e reconciliation; core/persistence-jpa/.../AbstractTest.java e PersistenceTestContext.java per test JPA. Non introdurre harness paralleli senza necessità dimostrata.
- La review confronta il change set reale e i test con le implementazioni native della versione effettivamente usata, oltre a correttezza, necessità e semplicità; gli scostamenti materiali devono avere motivazione concreta. Non considerare un ramo diverso equivalente senza verifica. I dettagli di scope, complexity budget e gate appartengono al round.
Fonti: workflow V1.2 §§ 5–9, POM root, Cross Checks, AbstractITCase, JPA tests.
Build and verification commands
Prerequisiti documentati: JDK 21, Maven >= 3.9.5, patch, memoria JVM adeguata e accesso alle dipendenze Maven. Per i FIT: artefatti installati localmente, servizi/porte e container di test disponibili, Docker ove richiesto. I comandi sono riferimenti nativi o selezioni dei plugin nativi, non prescrizioni per ogni round.
Purpose	Command	Notes
Build	mvn -PskipTests,all	Dalla root; build senza test/check (profilo con default goal clean install). CI: mvn -U -T 1C -P 'skipTests,all'.
Focused unit tests	mvn -f core/persistence-jpa/pom.xml test -Dtest=UserTest	Esempio di selezione Surefire su classe esistente; richiede dipendenze del modulo e ambiente di test. Non è un gate universale.
Focused integration tests	mvn -f fit/core-reference/pom.xml verify -Dit.test=RESTITCase	Selezione Failsafe usata da Cross Checks; build preliminare e servizi richiesti dal FIT.
Full verification	mvn clean install	Dalla root, build standard documentata; le varianti di deployment/estensione richiedono i rispettivi profili.
FIT Tomcat/PostgreSQL	mvn -f fit/core-reference/pom.xml verify	Dopo build preliminare; opzioni esatte in FIT Tomcat/PostgreSQL.
Static or architecture checks	mvn checkstyle:check tools:verify-legal-files modernizer:modernizer apache-rat:check	Comando nativo di Cross Checks, dopo build.
Documentation	mvn -N -P site clean generate-resources	Dalla root; output in target/generated-docs/.


Profili FIT documentati/configurati: mysql-it, mariadb-it, oracle-it, neo4j-it, elasticsearch-it, opensearch-it, payara-it, wildfly-it e ulteriori profili nel POM. Per opzioni, dipendenze, esclusioni e modalità debug consultare Building, POM root, FIT POM, Cross Checks, FIT Tomcat/PostgreSQL, Neo4j CI. Non sostituire i test di integrazione richiesti con mock o ispezione statica. I singoli round assegnano developer verification e, se necessario, user qualification gate.
Git and delivery constraints
Regola inderogabile: entrambi i repository GitHub (andrea-patricelli/syncope e apache/syncope) sono accessibili soltanto in lettura. Nessun commit e nessun push, mai, sul fork o sull'upstream. Sono vietate tutte le scritture remote, inclusi branch, tag, ref, PR, issue, commenti, label, review, merge, avvio/rilancio CI, release e deploy; nessun aggiramento mediante fork aggiuntivi, bot, API o altri strumenti.

Il checkout locale di andrea-patricelli/syncope è il solo workspace previsto per eventuali implementazioni. La modifica locale dei sorgenti è consentita esclusivamente entro un round approvato, dopo verifica di branch, HEAD, working tree e modifiche preesistenti. Non modificare un checkout dell'upstream. Non effettuare commit locali, staging, amend, rebase, reset, cherry-pick, merge, creazione/cambio branch o worktree. Non eseguire git pull o git fetch che aggiornino checkout o riferimenti locali. Sono consentite ispezioni Git locali e consultazioni remote in sola lettura.

Collocazione convenzionale: .codex-context/PROJECT_CONTEXT.md; documenti di round in .codex-context/rounds/. Il contesto è consegnato separatamente dal repository. Non pubblicare documenti operativi upstream e non modificare .gitignore o l'indice per adottare il workflow. La gestione locale dei documenti, ignore e backup va ancora definita.

Codex aggiorna il Project Context solo se il round lo prevede esplicitamente; normalmente aggiorna soltanto Completion notes nel round. Chiusura tecnica, accettazione del product owner e pubblicazione sono stati distinti; quest'ultima non è autorizzata agli assistenti. Le regole generali degli AGENTS.md non attenuano il divieto specifico di scrittura remota e di commit/push.
Approved decisions
ID	Decision	Rationale	Introduced by
DEC-001	Repository di lavoro andrea-patricelli/syncope, branch SYNCOPE-2013; apache/syncope è solo upstream comparativo.	Baseline del fork e branch per il prossimo lavoro indicati dal product owner.	Product owner, 2026-12-03.
DEC-002	Adottare il workflow Browser → Codex → Review V1.2.	Separare pianificazione, implementazione e review indipendente, con confronto dei pattern nativi.	Product owner, 2026-12-01; workflow V1.2.
DEC-003	Accesso ai repository GitHub esclusivamente in lettura; divieto assoluto di commit e push su fork e upstream.	Preservare il controllo del product owner sulle operazioni remote e Git.	Product owner, 2026-12-01, confermato 2026-12-03.
DEC-004	Usare il template Project Context di Tirasapedia.	Uniformare la struttura del contesto operativo.	Richiesta del product owner; template.


Le altre informazioni tecniche descrivono l'implementazione osservata nel fork alla revisione indicata; non costituiscono approvazione di ulteriori scelte progettuali.
Known constraints and verified gaps
- Nella radice del tree del fork alla revisione fissata non sono presenti AGENTS.md e .codex-context; ciò non dimostra l'assenza di istruzioni nei sottoambiti, nel checkout locale o nei file ignorati. ~/.codex/AGENTS.md, istruzioni locali applicabili, HEAD e working tree locali non sono disponibili.
- La baseline del fork è divergente dall'upstream corrente apache/syncope:4_1_X: merge-base ee8345fc2bb32bdf820a21e00dc4e50f08b523aa, un commit esclusivo sul fork (a8c11eeddfa3e7942e192248e786c09249160912) e un commit esclusivo sull'upstream (15d94e098e5dbe94ce8749015ac78e1d44ab0f29). Il commit esclusivo del fork aggiorna UserIssuesITCase.java aggiungendo/modificando il test issueSYNCOPE2013(). Il commit esclusivo upstream riguarda l'autorizzazione realm per membership di gruppo e assegnazione dei manager. Non assumere che il branch upstream corrente sia identico alla baseline del fork o copiare automaticamente le sue modifiche.
- Il test issueSYNCOPE2013() in UserIssuesITCase prepara tre schemi plain read-only (externalKey, anotherExternalKey, anotherLDAPExternalKey), li associa alla classe minimal user, configura uidOnCreate su due risorse REST (una duplicata) e una risorsa LDAP, crea un utente e verifica tre propagation status SUCCESS e la presenza dei tre attributi sull'entità. Il test è parte del codice di baseline, ma non è stato eseguito in questa verifica e non costituisce da solo una specifica completa o un round approvato.
- Non sono stati verificati effective POM, dipendenze risolte, ambiente locale, topologia, backend effettivi o configurazioni esterne. I riferimenti ai test descrivono infrastrutture e comandi, non attestazioni di qualificazione del prodotto.
- SECURITY.md elenca serie precedenti e non permette di dedurre lo stato ufficiale del supporto 4.1. Neo4j è esplicitamente documentato come non stabile per produzione. L'esempio di RealmLogic.list in entitlements.adoc non riflette l'attuale annotazione isAuthenticated() e i controlli specifici del codice. Il FIT POM dichiara Cargo tomcat11x ma scarica la versione Tomcat parametrizzata a 10.1.62: non dedurne il supporto Tomcat 11. Queste discrepanze non sono attività autorizzate.
- Il prompt della §12 del workflow V1.2 cita ancora la versione 1.1; si applica la 1.2 esplicitamente richiesta, senza modificare lo standard.
Fonti: compare fork/upstream, commit upstream esclusivo, test SYNCOPE-2013, SECURITY, System Requirements, RealmLogic, Entitlements, FIT POM, POM root, .gitignore.
Open decisions
- Acquisizione di ~/.codex/AGENTS.md e verifica degli eventuali AGENTS.md locali applicabili.
- Verifica del checkout locale: confermare che punti al fork andrea-patricelli/syncope, branch SYNCOPE-2013, e raccogliere HEAD, working tree e modifiche preesistenti senza alterarle.
- Configurazione di riferimento del checkout e dell'ambiente di verifica (backend, profili, servizi esterni) da concordare quando rilevante al lavoro; non sceglierla arbitrariamente.
- Il branch SYNCOPE-2013 è la base del prossimo lavoro, ma obiettivo, requisiti, scope, non-goal e criteri di accettazione devono essere definiti nel relativo round. Il test esistente non li sostituisce.
Non è ancora stato definito un round attivo. La verifica del checkout locale e l'acquisizione degli AGENTS.md applicabili sono prerequisiti per il primo round operativo.

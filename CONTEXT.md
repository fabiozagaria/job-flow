# JobFlow — Context

Ultimo aggiornamento: 2026-12-24 (v0.1.0; job JPG → PNG e YouTube → MP3 simulati, `ProcessorRegistry`, migrazioni da V4 a V6)

## Obiettivo

JobFlow è il progetto portfolio principale successivo a Expense Tracker. Deve mostrare capacità di progettare sistemi asincroni e ragionare oltre il CRUD tradizionale.

## Sprint Goal corrente

Un client crea un job e JobFlow riesce a elaborarlo asincronamente fino a uno stato terminale verificabile.

## Stato reale verificato

- Progetto Spring Boot inizializzato con Maven, Spring Boot 4.1.1 e Java 21 come target.
- Dipendenze: Spring Web MVC, Spring Data JPA, Validation, PostgreSQL Driver, Flyway, springdoc-openapi 3.2.0 (Swagger UI), Lombok e MapStruct 1.6.3 (con `lombok-mapstruct-binding`).
- PostgreSQL configurato su database `job_flow` (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` con default locali; password da `DB_PASSWORD`, non versionata). Dal 17 novembre 2026 sostituisce MySQL. Schema gestito da Flyway (`db/migration`: `V1__init_schema.sql`, `V2__rename_work_result_to_input_result.sql`, `V3__add_job_failure_reason.sql`, `V4__add_image_jobs.sql`, `V5__add_audio_jobs.sql`, `V6__widen_pdf_text_body.sql`), Hibernate in `validate`.
- `Job`: entity con `id`, `name`, `input` (`JobInput`), `result` (`JobResult`) e `StatusJob`.
- `StatusJob`: `CREATED`, `PROCESSING`, `COMPLETED`, `FAILED`, persistito con `EnumType.STRING`.
- `JobInput` (fino al 22 dicembre 2026 `Work`): entity astratta con ereditarietà `JOINED`.
- Input concreti: `PdfJobInput` (`title`, `textBody`), `ImageJobInput` (`fileName`, `.jpg`/`.jpeg`) e `AudioJobInput` (`url`: solo `https`, `youtube.com/watch?v=` o `youtu.be/`; niente Shorts né playlist).
- `JobResult` (fino al 22 dicembre 2026 `Result`): entity astratta con ereditarietà `JOINED`; concreti `PdfJobResult` (`title`, `description`), `ImageJobResult` e `AudioJobResult` (`description`).
- Job → JobInput e Job → JobResult sono associazioni unidirezionali `@OneToOne`.
- Job → JobInput usa `CascadeType.PERSIST`.
- `JobRepository extends JpaRepository<Job, Long>` implementato.
- `CreatePdfJobRequest`, `CreateImageJobRequest` e `CreateAudioJobRequest` implementati come record con Bean Validation.
- `JobService.createPdfJob(...)`, `createImageJob(...)` e `createAudioJob(...)` costruiscono solo il proprio input; il metodo privato comune `create(name, input)` crea il Job, assegna `CREATED`, salva il Job e pubblica `JobCreatedEvent(jobId)` dentro la transazione.
- `JobWorker` è un bean con `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` su `handleJobCreated`: parte solo dopo il commit e gira su un thread separato (verificato: `task-1`). `SpringConfig` abilita `@EnableAsync`.
- `JobService.markAsProcessing(long jobId)` (`@Transactional`): legge il Job, lancia `StatusJobNotAllowedException` (messaggio con id e stato) se non è `CREATED`, altrimenti lo porta a `PROCESSING` (dirty checking, nessuna `save`) e restituisce il suo `JobInput`.
- `GlobalExceptionHandler` mappa anche `StatusJobNotAllowedException` su 409 (`errorName=STATUS_JOB_NOT_ALLOWED`). Oggi nessun endpoint cambia lo stato, quindi quel ramo non è raggiungibile da HTTP: serve se un giorno ci sarà.
- `JobService.markAsCompleted(jobId, result)` e `markAsFailed(jobId, failureReason)` (`@Transactional`): solo da `PROCESSING`, altrimenti `StatusJobNotAllowedException`; risultato `null` o motivo vuoto → `IllegalArgumentException`. Le chiama `JobWorker`. `Job.result` usa `CascadeType.PERSIST` (senza, Hibernate lancia `TransientPropertyValueException` al flush, e i test con Mockito non lo vedono).
- `JobController` espone `POST /jobs/pdf`, `POST /jobs/image`, `POST /jobs/audio` e `GET /jobs/{id}`; tutti restituiscono `JobResponse` (`id`, `name`, `status`, `failureReason`, `result`) tramite `JobMapper`. `result` è `null` finché il job non è `COMPLETED`; per il PDF contiene `title` e `description` (`PdfJobResultResponse`). Il mapper usa `@SubclassMapping`: ogni nuovo tipo di risultato va aggiunto lì, altrimenti la `GET` fallisce a runtime.
- `JobMapper` (MapStruct, `componentModel = "spring"`) mappa `Job -> JobResponse`; `JobMapperImpl` è generato in compilazione.
- `GET /jobs/{id}`: `JobService.findById` lancia `JobNotFoundException`; `GlobalExceptionHandler` risponde 404 con `APIError` (`errorName=JOB_NOT_FOUND`, `path`, `msg`, `status`, `timestamp`).
- Le `POST` usano `ResponseEntity.created(...)`; `Location` punta sempre a `/jobs/{id}`, qualunque sia l'endpoint di creazione.
- Test automatici: 66 test: `JobServiceTest` (20 esecuzioni, Mockito), `JobControllerTest` (23, `@WebMvcTest`, service mockato), `PdfJobProcessorTest` (3), `ImageJobProcessorTest` (4), `AudioJobProcessorTest` (2), `ProcessorRegistryTest` (3), `JobWorkerTest` (1), `JobServiceIntegrationTest` (3), `JobWorkerIntegrationTest` (6) e `contextLoads` (1); gli ultimi tre gruppi richiedono PostgreSQL. Tutti sono passati il 24 dicembre 2026 con un PostgreSQL 16 locale. Il 22 dicembre 2026 la `V2` è stata applicata a un database `V1` con un job già salvato. `V2`-`V6` non verificate su Neon.
- Test manuale eseguito con Postman: `POST /jobs` ha restituito **201 Created**, id generato e status `CREATED`.
- Persistenza verificata a mano su MySQL (28 settembre 2026, prima della migrazione a PostgreSQL): Job e GeneratePdfWork risultano salvati correttamente tramite cascade.
- `PdfJobProcessor` (`Processor<PdfJobInput, PdfJobResult>`), `ImageJobProcessor` (`Processor<ImageJobInput, ImageJobResult>`) e `AudioJobProcessor` (`Processor<AudioJobInput, AudioJobResult>`) sono simulati tramite `WorkSimulator`, che attende `jobflow.processor.delay` (5s), poi fallisce con probabilità `jobflow.processor.failure-rate` (0.3) con un motivo scelto da una lista, altrimenti il processor restituisce un risultato con descrizione ricavata dall'input. `JobWorker` li chiama fuori da ogni transazione: `JobProcessingException` → `FAILED` con il suo messaggio; qualsiasi altra `RuntimeException` → log con stack trace e `FAILED` con un motivo generico. Un input senza processor finisce anch'esso in `FAILED` con il motivo generico.
- `ProcessorRegistry` riceve da Spring tutti i `Processor` e li indicizza per `inputType()`; due processor per lo stesso input fermano l'avvio.
- `textBody`: fino a 500 caratteri sia nella request sia in `pdf_job_inputs.text_body` (`V6`; prima la colonna era `VARCHAR(255)` e la `POST` rispondeva 500).
- Coda: l'executor di Spring con 5 thread (`spring.task.execution.pool.core-size=5`, deciso il 22 dicembre 2026; il default è 8) e coda in memoria illimitata. Requisito: i job in attesa partono in ordine di arrivo (l'ordine di fine non è garantito). Un test verifica che con 7 job ne girino 5, che gli ultimi 2 aspettino in `CREATED` e che al primo posto libero parta il sesto. Virtual thread non usati: con `spring.threads.virtual.enabled=true` Spring Boot lascia il pool e il limite andrebbe rifatto. Limite noto: dopo un riavvio i job in `CREATED` o `PROCESSING` restano lì; lo stesso se fallisce il salvataggio dell'esito.
- Swagger UI: `OpenApiConfig` (springdoc) descrive l'API; `server.forward-headers-strategy=framework` fa usare gli header del proxy, così «Try it out» e `Location` puntano a https.
- Deploy: `Dockerfile` multi-stage (Java 21), `docker-compose.yml` (postgres:17 + app), `docker-entrypoint.sh` che converte `DATABASE_URL` nell'URL JDBC (senza parametri) e ne ricava `DB_USER`/`DB_PASSWORD` se mancano; un `DATABASE_URL` che non inizia con `postgresql://` o `postgres://` (es. il formato JDBC di Neon) ferma l'avvio senza stampare il valore, e Blueprint `render.yaml` (solo il web Docker: `DATABASE_URL` e `SPRING_PROFILES_ACTIVE` si impostano a mano).
- Database su Neon dal 19 novembre 2026, al posto di `jobflow-db` (PostgreSQL Free di Render, scadeva dopo 30 giorni): progetto `jobflow` (`cool-band-65912836`, `aws-eu-central-1`), branch `main`, PostgreSQL 18.7. Profilo `neon` (`application-neon.properties`): TLS `verify-full`, `channelBinding=require`, pool di massimo 3 connessioni senza connessioni a riposo. `neon.ts` e `package.json` servono solo alla CLI `neon`. Verificato: 11 test passati con PostgreSQL 18; `docker-entrypoint.sh` avviato due volte con `SPRING_PROFILES_ACTIVE=neon` su PostgreSQL 18.7 locale (TLS spento solo per la prova): Flyway applica V1 e poi trova lo schema aggiornato, `POST /jobs` crea il Job e `GET /jobs/1` lo ritrova dopo il riavvio, `GET /jobs/999` risponde 404; con TLS imposto l'avvio contro un server senza SSL viene rifiutato; il database Neon risponde tramite l'endpoint SQL su HTTPS (ancora senza tabelle). Non verificati: connessione JDBC dell'app al database Neon reale e deploy su Render. Il vecchio `jobflow-db` resta su Render finché non lo si elimina a mano: togliendolo dal Blueprint Render non lo cancella. Secondo la scheda del portfolio è online su Render con Swagger UI (`https://jobflow-dbnm.onrender.com/swagger-ui.html`); non riverificato qui.

## Decisioni architetturali stabili

- Il dominio centrale è il **Job**, non il documento PDF.
- Lifecycle v0.1: `CREATED -> PROCESSING -> COMPLETED | FAILED`.
- Transizioni incoerenti (decisione del 22 dicembre 2026, sostituisce il guard idempotente del 3 novembre): lanciano sempre `StatusJobNotAllowedException`, anche `PROCESSING -> PROCESSING`. Le chiama solo il backend, quindi segnalano un bug e finiscono nei log. Da rivedere se arrivano retry o una coda, dove i doppioni sono normali.
- Perimetro: progetto dimostrativo per studiare worker e code. Il client può solo creare un job e leggerlo; niente utenti né cambi di stato da fuori. RabbitMQ è un possibile passo successivo.
- `CREATED` include inizialmente il significato di "in attesa di elaborazione"; niente `QUEUED` prematuro.
- Il tipo concreto del JobInput identifica il lavoro; niente coppia ridondante `type + payload`.
- JobInput = i dati in ingresso, cosa va fatto. Nomi scelti il 22 dicembre 2026: `Work`/`Result` non dicevano quale fosse input e quale output.
- Processor = elaborazione specializzata.
- JobResult = output prodotto. Non ripete l'input: per il PDF avrà una `description` ricavata dall'input.
- Simulazione (decisa e implementata il 22 dicembre 2026): un processor finto aspetta e poi riesce o fallisce a caso (circa 70/30 o 80/20); il caso decide solo l'esito, non il contenuto del risultato.
- Un endpoint di creazione per ogni tipo di lavoro (24 dicembre 2026): ogni richiesta ha il suo DTO e la sua validazione, senza JSON polimorfico. `POST /jobs` è stato sostituito da `POST /jobs/pdf`.
- YouTube → MP3 resta simulato: scaricare l'audio in genere viola i termini di YouTube. Il terzo tipo è stato aggiunto senza modificare `JobWorker` né `ProcessorRegistry`.
- ProcessorRegistry = risolve il Processor compatibile senza spargere `if`/`switch` nel Worker.
- JobWorker = orchestra lifecycle ed esecuzione.
- Queue = eventuale meccanismo di attesa/consegna, separato dal Worker.
- Il Job possiede il nuovo JobInput nella creazione: `CascadeType.PERSIST` è sufficiente; non usare `CascadeType.ALL` senza una motivazione sul lifecycle.
- PostgreSQL (dal 17 novembre 2026, prima MySQL) è la source of truth dei Job; lo schema è versionato con Flyway.
- Redis può essere studiato e introdotto con una responsabilità concreta (es. cache, TTL, idempotenza/lock quando necessario), non come sostituto del database né solo per curriculum.
- RabbitMQ, microservizi, realtime e Spring AI entrano progressivamente solo quando risolvono un problema concreto.

## Modello corrente

```text
Job
├── id
├── name
├── status
├── input -> JobInput
└── result -> JobResult

JobInput
├── PdfJobInput
│   ├── title
│   └── textBody
├── ImageJobInput
│   └── fileName
└── AudioJobInput
    └── url

JobResult
├── PdfJobResult
│   ├── title
│   └── description
├── ImageJobResult
│   └── description
└── AudioJobResult
    └── description
```

Decisione del 22 dicembre 2026, implementata: il motivo del fallimento sta su `Job` (`failureReason`, nullable), non in `JobResult`, perché non è un output. Firme: `markAsCompleted(long jobId, JobResult result)` e `markAsFailed(long jobId, String failureReason)`, entrambe solo da `PROCESSING`. Nella simulazione il motivo è scelto a caso da una piccola lista.

## Primo slice di persistenza (28 settembre 2026, storico)

Primo slice verificato, allora su MySQL:

```text
POST /jobs
    -> DTO validato
    -> JobService
    -> GeneratePdfWork
    -> Job(CREATED)
    -> JobRepository.save(job)
    -> CascadeType.PERSIST
    -> database (allora MySQL, oggi PostgreSQL)
    -> 201 Created + JobResponse
```

Allora `PdfJobInput` si chiamava `GeneratePdfWork`. Questo incremento è verificato tramite Postman e controllo della persistenza nel database.

## WIP / punto preciso di ripresa

**Ciclo del worker completo in locale: lo Sprint Goal è raggiunto con un processor simulato.**

Risolto in tutor mode: domande 1 (worker `AFTER_COMMIT`), 2 (i cambi di stato stanno in metodi transazionali di `JobService`, non nel worker: su `task-1` non c'è transazione), 5 (`@Async` per ora, Executor dedicato rimandato) , 3 (`ProcessorRegistry`) e 4 (il worker cattura l'errore del processor e chiama `markAsFailed`).

Da fare, nell'ordine:

1. Da valutare per la v0.2: job rimasti in `CREATED` o `PROCESSING` dopo un riavvio. Prima il recupero da PostgreSQL, RabbitMQ solo se serve un worker separato.
2. Risposta 400 strutturata (`APIError`) che indichi il campo sbagliato.
3. CI che esegua i test a ogni PR.

Da ricordare: `assertThat(x == y)` senza `.isTrue()`/`.isEqualTo()` non verifica niente, quindi ogni test nuovo va provato rompendo il codice. Secondo la scheda del portfolio del 17 novembre, su PostgreSQL in locale sono verificati `POST /jobs` (201), `GET /jobs/{id}` (200 e 404) e il passaggio asincrono a `PROCESSING`; non riverificato in questa sessione.

Redis può essere affiancato come studio mirato senza interrompere il Sprint Goal.

## Metodo di lavoro

Tutor mode: prima ragionamento di Fabio, poi indizi progressivi. Evitare implementazioni complete copia-incolla salvo richiesta esplicita. Una sola attività importante in corso. Repository reale > memoria; Notion non si usa più.

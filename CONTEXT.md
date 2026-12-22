# JobFlow — Context

Ultimo aggiornamento: 2026-12-22 (Work/Result rinominati in JobInput/JobResult, migrazione V2)

## Obiettivo

JobFlow è il progetto portfolio principale successivo a Expense Tracker. Deve mostrare capacità di progettare sistemi asincroni e ragionare oltre il CRUD tradizionale.

## Sprint Goal corrente

Un client crea un job e JobFlow riesce a elaborarlo asincronamente fino a uno stato terminale verificabile.

## Stato reale verificato

- Progetto Spring Boot inizializzato con Maven, Spring Boot 4.1.1 e Java 21 come target.
- Dipendenze: Spring Web MVC, Spring Data JPA, Validation, PostgreSQL Driver, Flyway, springdoc-openapi 3.2.0 (Swagger UI), Lombok e MapStruct 1.6.3 (con `lombok-mapstruct-binding`).
- PostgreSQL configurato su database `job_flow` (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` con default locali; password da `DB_PASSWORD`, non versionata). Dal 17 novembre 2026 sostituisce MySQL. Schema gestito da Flyway (`db/migration`: `V1__init_schema.sql`, `V2__rename_work_result_to_input_result.sql`), Hibernate in `validate`.
- `Job`: entity con `id`, `name`, `input` (`JobInput`), `result` (`JobResult`) e `StatusJob`.
- `StatusJob`: `CREATED`, `PROCESSING`, `COMPLETED`, `FAILED`, persistito con `EnumType.STRING`.
- `JobInput` (fino al 22 dicembre 2026 `Work`): entity astratta con ereditarietà `JOINED`.
- Primo input concreto: `PdfJobInput` con `title` e `textBody`.
- `JobResult` (fino al 22 dicembre 2026 `Result`): entity astratta con ereditarietà `JOINED`; primo concreto `PdfJobResult` con `title` e `description`.
- Job → JobInput e Job → JobResult sono associazioni unidirezionali `@OneToOne`.
- Job → JobInput usa `CascadeType.PERSIST`.
- `JobRepository extends JpaRepository<Job, Long>` implementato.
- `CreatePdfJobRequest` implementato come record con Bean Validation.
- `JobService.createPdfJob(...)` costruisce PdfJobInput e Job, assegna `CREATED`, salva il Job e pubblica `JobCreatedEvent(jobId)` dentro la transazione.
- `JobWorker` è un bean con `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` su `handleJobCreated`: parte solo dopo il commit e gira su un thread separato (verificato: `task-1`). `SpringConfig` abilita `@EnableAsync`.
- `JobService.markAsProcessing(long jobId)` (`@Transactional`): legge il Job, lancia `StatusJobNotAllowedException` (messaggio con id e stato) se non è `CREATED`, altrimenti lo porta a `PROCESSING` (dirty checking, nessuna `save`). Il worker la chiama. Verificato a runtime il 1 novembre 2026 (allora su MySQL): dopo `POST /jobs` lo status è `PROCESSING`.
- `GlobalExceptionHandler` mappa anche `StatusJobNotAllowedException` su 406 (`errorName=STATUS_JOB_NOT_ALLOWED`), ma oggi nessuna richiesta HTTP chiama `markAsProcessing`: quel ramo non è raggiungibile, e 406 riguarda la content negotiation, non un conflitto di stato. Da rivedere.
- `JobController` espone `POST /jobs` e `GET /jobs/{id}`; entrambi restituiscono `JobResponse` (`id`, `name`, `status`) tramite `JobMapper`.
- `JobMapper` (MapStruct, `componentModel = "spring"`) mappa `Job -> JobResponse`; `JobMapperImpl` è generato in compilazione.
- `GET /jobs/{id}`: `JobService.findById` lancia `JobNotFoundException`; `GlobalExceptionHandler` risponde 404 con `APIError` (`errorName=JOB_NOT_FOUND`, `path`, `msg`, `status`, `timestamp`).
- `POST /jobs` usa `ResponseEntity.created(...)`; Location viene costruita per la risorsa creata.
- Test automatici: `JobServiceTest` (6, Mockito, incluso `markAsProcessing` su job in `CREATED` e su job già in `PROCESSING`), `JobControllerTest` (5, `@WebMvcTest` con service mockato: 200, 404, 201 + Location, 400 su nome vuoto e su titolo troppo lungo) e `JobflowApplicationTests` (`contextLoads`, richiede PostgreSQL). Tutti i 12 test sono passati il 22 dicembre 2026 con un PostgreSQL 16 locale; lo stesso giorno la `V2` è stata applicata a un database `V1` con un job già salvato, ritrovato dopo l'aggiornamento. Non verificata su Neon. Non esiste un test del listener.
- Test manuale eseguito con Postman: `POST /jobs` ha restituito **201 Created**, id generato e status `CREATED`.
- Persistenza verificata a mano su MySQL (28 settembre 2026, prima della migrazione a PostgreSQL): Job e GeneratePdfWork risultano salvati correttamente tramite cascade.
- `PdfJobResult` (tabella `pdf_job_results`) esiste come entity, ma nessun codice la produce. `Processor<I, O>` esiste solo come interfaccia; `ProcessorRegistry` e un processor concreto non sono ancora implementati. Il worker non porta ancora il Job a `COMPLETED`/`FAILED`.
- Swagger UI: `OpenApiConfig` (springdoc) descrive l'API; `server.forward-headers-strategy=framework` fa usare gli header del proxy, così «Try it out» e `Location` puntano a https.
- Deploy: `Dockerfile` multi-stage (Java 21), `docker-compose.yml` (postgres:17 + app), `docker-entrypoint.sh` che converte `DATABASE_URL` nell'URL JDBC (senza parametri) e ne ricava `DB_USER`/`DB_PASSWORD` se mancano; un `DATABASE_URL` che non inizia con `postgresql://` o `postgres://` (es. il formato JDBC di Neon) ferma l'avvio senza stampare il valore, e Blueprint `render.yaml` (solo il web Docker: `DATABASE_URL` e `SPRING_PROFILES_ACTIVE` si impostano a mano).
- Database su Neon dal 19 novembre 2026, al posto di `jobflow-db` (PostgreSQL Free di Render, scadeva dopo 30 giorni): progetto `jobflow` (`cool-band-65912836`, `aws-eu-central-1`), branch `main`, PostgreSQL 18.7. Profilo `neon` (`application-neon.properties`): TLS `verify-full`, `channelBinding=require`, pool di massimo 3 connessioni senza connessioni a riposo. `neon.ts` e `package.json` servono solo alla CLI `neon`. Verificato: 11 test passati con PostgreSQL 18; `docker-entrypoint.sh` avviato due volte con `SPRING_PROFILES_ACTIVE=neon` su PostgreSQL 18.7 locale (TLS spento solo per la prova): Flyway applica V1 e poi trova lo schema aggiornato, `POST /jobs` crea il Job e `GET /jobs/1` lo ritrova dopo il riavvio, `GET /jobs/999` risponde 404; con TLS imposto l'avvio contro un server senza SSL viene rifiutato; il database Neon risponde tramite l'endpoint SQL su HTTPS (ancora senza tabelle). Non verificati: connessione JDBC dell'app al database Neon reale e deploy su Render. Il vecchio `jobflow-db` resta su Render finché non lo si elimina a mano: togliendolo dal Blueprint Render non lo cancella. Secondo la scheda del portfolio è online su Render con Swagger UI (`https://jobflow-dbnm.onrender.com/swagger-ui.html`); non riverificato qui.

## Decisioni architetturali stabili

- Il dominio centrale è il **Job**, non il documento PDF.
- Lifecycle v0.1: `CREATED -> PROCESSING -> COMPLETED | FAILED`.
- `CREATED` include inizialmente il significato di "in attesa di elaborazione"; niente `QUEUED` prematuro.
- Il tipo concreto del JobInput identifica il lavoro; niente coppia ridondante `type + payload`.
- JobInput = i dati in ingresso, cosa va fatto. Nomi scelti il 22 dicembre 2026: `Work`/`Result` non dicevano quale fosse input e quale output.
- Processor = elaborazione specializzata.
- JobResult = output prodotto. Non ripete l'input: per il PDF avrà una `description` ricavata dall'input.
- Simulazione (decisa il 22 dicembre 2026, non implementata): un processor finto aspetta e poi riesce o fallisce a caso (circa 70/30 o 80/20); il caso decide solo l'esito, non il contenuto del risultato.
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
└── PdfJobInput
    ├── title
    └── textBody

JobResult
└── PdfJobResult
    ├── title
    └── description
```

Decisione del 22 dicembre 2026, non implementata: il motivo del fallimento sta su `Job` (`failureReason`, nullable), non in `JobResult`, perché non è un output. Firme previste: `markAsCompleted(long jobId, JobResult result)` e `markAsFailed(long jobId, String failureReason)`, entrambe solo da `PROCESSING`. Nella simulazione il motivo è scelto a caso da una piccola lista.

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

**Completare il ciclo del worker: `PROCESSING -> COMPLETED | FAILED`.**

Risolto in tutor mode: domande 1 (worker `AFTER_COMMIT`), 2 (i cambi di stato stanno in metodi transazionali di `JobService`, non nel worker: su `task-1` non c'è transazione) e 5 (`@Async` per ora, Executor dedicato rimandato).

Da fare, nell'ordine:

1. Metodi paralleli in `JobService` per `COMPLETED` e `FAILED`, con test.
2. Guard idempotente in `markAsProcessing` (decisione del 3 novembre, non implementata): evento `CREATED` con job già in `PROCESSING` → ignorato con log a livello basso; job in `COMPLETED` o `FAILED` → eccezione di incoerenza. Il test sul job in `PROCESSING` andrà cambiato di conseguenza. Poi un test d'integrazione del listener (evento normale e duplicato).
3. Domanda 3: `ProcessorRegistry` per risolvere il `Processor` dal tipo concreto di `JobInput`, senza `if`/`switch`. Poi un processor finto.
4. Domanda 4: dove catturare l'errore del worker per portare il Job a `FAILED`. Oggi un'eccezione su `task-1` non la vede nessuno, perché il client ha già ricevuto 201.

Da ricordare: `assertThat(x == y)` senza `.isTrue()`/`.isEqualTo()` non verifica niente, quindi ogni test nuovo va provato rompendo il codice. Secondo la scheda del portfolio del 17 novembre, su PostgreSQL in locale sono verificati `POST /jobs` (201), `GET /jobs/{id}` (200 e 404) e il passaggio asincrono a `PROCESSING`; non riverificato in questa sessione.

Redis può essere affiancato come studio mirato senza interrompere il Sprint Goal.

## Metodo di lavoro

Tutor mode: prima ragionamento di Fabio, poi indizi progressivi. Evitare implementazioni complete copia-incolla salvo richiesta esplicita. Una sola attività importante in corso. Repository reale > Notion > memoria.

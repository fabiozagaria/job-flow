# JobFlow

## English overview

A Spring Boot API for creating and tracking background jobs in PostgreSQL. A worker runs each new job asynchronously through a simulated processor (PDF generation, JPG to PNG or YouTube URL to MP3 conversion) and records it as `COMPLETED` or `FAILED` with a reason. No real file is generated, and `GET /jobs/{id}` returns the simulated result.

[HTTP endpoints](#api-implementata) · [Local setup](#avvio-locale) · [First contribution](https://github.com/fabiozagaria/job-flow/issues/10)

**Versione corrente:** `v0.1.0`.

JobFlow è un progetto backend orientato all'elaborazione asincrona di job. Il primo obiettivo è accettare un lavoro, eseguirlo tramite worker ed esporre stato e risultato. L'esecuzione asincrona, traguardo della v0.1, è completata con processor simulati.

## Obiettivo della prima versione

Un client crea un job e JobFlow riesce a elaborarlo asincronamente fino a uno stato terminale verificabile.

## Primo vertical slice

Il primo workload è la **generazione di un documento PDF**. Il PDF serve a verificare l'infrastruttura asincrona: non è il dominio centrale del progetto. Il secondo è la **conversione JPG → PNG**, il terzo **URL YouTube → MP3**: anch'essi simulati.

## Modello corrente

```text
Job
├── id
├── name
├── status
├── input
└── result

JobInput
├── PdfJobInput
│   ├── title
│   └── textBody
├── ImageJobInput
│   └── fileName
└── AudioJobInput
    └── url
```

`JobInput` e `JobResult` sono entity astratte persistite con strategia JPA `JOINED`. Il `Job` mantiene associazioni unidirezionali `@OneToOne` verso di loro. La relazione Job → JobInput usa `CascadeType.PERSIST`: un nuovo input posseduto dal Job viene persistito insieme al Job senza estendere inutilmente il cascade ad altre operazioni.

`StatusJob` è persistito come stringa e contiene `CREATED`, `PROCESSING`, `COMPLETED` e `FAILED`.

Il JobInput descrive **cosa va fatto**, il JobResult cosa è stato prodotto. L'elaborazione è responsabilità di un `Processor<I, O>` specializzato, che dichiara il tipo gestito con `inputType()`; `ProcessorRegistry` trova quello giusto dal tipo concreto dell'input. Il Worker orchestra il lifecycle senza conoscere i singoli tipi di lavoro.

## API implementata

Sono presenti gli endpoint di creazione e lettura:

```text
POST /jobs/pdf
POST /jobs/image
POST /jobs/audio
GET /jobs/{id}
```

Ogni tipo di lavoro ha il suo endpoint e la sua request con Bean Validation (`CreatePdfJobRequest`, `CreateImageJobRequest`, `CreateAudioJobRequest`); `POST /jobs` non esiste più. Il backend costruisce il `JobInput` concreto e il `Job`, assegna autonomamente lo stato iniziale `CREATED` e persiste il Job tramite `JobRepository`.

La risposta usa `JobResponse`, include l'id generato, il nome e lo stato, restituisce **201 Created** e un header `Location` riferito alla risorsa creata (`/jobs/{id}`).

La persistenza è stata verificata manualmente con Postman (28 settembre 2026, allora su MySQL): il Job e il relativo input (allora `GeneratePdfWork`) vengono salvati correttamente tramite cascade. Dal 17 novembre 2026 il database è PostgreSQL, con schema versionato da Flyway.

## Flusso obiettivo v0.1

```text
Client
  |
POST /jobs/{tipo}
  |
Job CREATED
  |
risposta rapida con jobId
  |
Worker
  |
PROCESSING
  |
Processor (simulato)
  |
COMPLETED ----> risultato salvato
     \
      -> FAILED
```

`CREATED` rappresenta anche l'attesa di elaborazione nella prima versione. Non viene introdotto `QUEUED` finché non serve una distinzione reale.

## Stato e prossimo incremento

Il primo slice di creazione e persistenza è verificato. `GET /jobs/{id}` è implementato e coperto da test automatici (200, 404 con `APIError` `JOB_NOT_FOUND`); secondo la scheda del portfolio del 17 novembre è stato verificato anche in locale su PostgreSQL.

Il ciclo asincrono in-process è completo: `JobCreatedEvent` dopo il commit, `JobWorker` (`@Async`) porta il Job a `PROCESSING`, chiama il processor simulato trovato da `ProcessorRegistry` e registra `COMPLETED` con il risultato o `FAILED` con il motivo. La simulazione si regola con `jobflow.processor.delay` (default `5s`) e `jobflow.processor.failure-rate` (default `0.3`). Al massimo 5 job sono in lavorazione insieme (`spring.task.execution.pool.core-size=5`); gli altri aspettano in `CREATED`, nella coda in memoria e senza tetto dell'executor di Spring: se l'app si riavvia, i job in attesa o in lavorazione restano in `CREATED` o `PROCESSING`.

Redis verrà studiato e introdotto solo con una responsabilità concreta; PostgreSQL rimane la source of truth dei Job.

Il motivo di un Job fallito sta in `Job.failureReason` ed è restituito da `GET /jobs/{id}`.

## Scope v0.1

1. Verifica a runtime di `GET /jobs/{id}` su ID esistente e inesistente: fatta in locale su PostgreSQL secondo la scheda del portfolio; la logica è coperta anche da test automatici.
2. Processor PDF simulato: fatto.
3. Esecuzione con Worker in-process: fatta.
4. `PROCESSING`, `COMPLETED` e `FAILED` con risultato o errore persistiti: fatto.
5. Recuperare il risultato con `GET /jobs/{id}`: fatto. I percorsi di successo e fallimento sono verificati dai test.

La v0.1 è completa (24 dicembre 2026). Il criterio: termina quando un job può essere creato, elaborato e concluso con un esito verificabile. Realtime, retry complessi, cancellazione, Redis, RabbitMQ, separazione API/worker e Spring AI restano opzioni successive, da scegliere soltanto per un problema concreto.

## Implementato e ancora mancante

- Implementati: entity JPA, input e risultati PDF, immagine e audio, `ProcessorRegistry`, repository, `POST /jobs/pdf`, `POST /jobs/image`, `POST /jobs/audio`, `GET /jobs/{id}` e `JobMapper` (MapStruct) per `Job -> JobResponse`.
- `PdfJobResult` (`title`, `description`) è prodotto dal processor simulato: nessun file PDF viene generato. Lo stesso vale per `ImageJobResult` (`description`): nessuna immagine viene convertita; e per `AudioJobResult` (`description`): YouTube non viene contattato.
- `JobWorker` ascolta `JobCreatedEvent` dopo il commit (`@Async`) e porta il Job fino a `COMPLETED` o `FAILED`, chiamando il processor fuori da ogni transazione.
- `GET /jobs/{id}` restituisce un DTO e risponde 404 strutturato se il Job non esiste; la verifica in locale su PostgreSQL è riportata nella scheda del portfolio.
- L'API è documentata con Swagger UI (springdoc). Non è presente un frontend. Non sono ancora implementati autenticazione, Redis o messaging.

## Avvio locale

Richiede Java 21, Maven e PostgreSQL. Con Docker: `DB_PASSWORD=... docker compose up` avvia PostgreSQL 17 e l'API. Senza Docker servono un database `job_flow` su `localhost:5432` e le variabili d'ambiente `DB_PASSWORD` (obbligatoria) e, se diversi dai default, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` (default `postgres`). Non versionare credenziali reali.

```bash
./mvnw spring-boot:run
```

Su Windows usare `mvnw.cmd`. L'API usa la porta predefinita Spring Boot, `8080`. Lo schema è creato dalle migrazioni Flyway (`src/main/resources/db/migration`) e Hibernate lo valida (`ddl-auto=validate`). Swagger UI è su `/swagger-ui.html`. Il Blueprint `render.yaml` descrive il deploy su Render.

### Database su Neon

Dal 19 novembre 2026 il database di produzione è PostgreSQL su [Neon](https://neon.com) (piano Free: 100 ore di calcolo al mese e 1 GB per progetto), al posto del PostgreSQL Free di Render, che scadeva dopo 30 giorni. Progetto Neon `jobflow` (`cool-band-65912836`, regione `aws-eu-central-1`), branch `main`, PostgreSQL 18.

Su Render, nel servizio `jobflow`:

1. `DATABASE_URL`: la connessione **diretta** di Neon (Connect → pooled connection spenta; l'host non contiene `-pooler`, perché Neon sconsiglia il pooler per Flyway), nel formato `postgresql://utente:password@host/neondb?...` (scheda "Connection string" di Connect, **non** la scheda Java/JDBC: un URL che non inizia con `postgresql://` ferma l'avvio con un messaggio chiaro). `docker-entrypoint.sh` la converte nell'URL JDBC togliendo i parametri e ne ricava `DB_USER` e `DB_PASSWORD`, se non sono impostati a parte.
2. `SPRING_PROFILES_ACTIVE=neon`, da impostare per ultima: `application-neon.properties` impone TLS con verifica del certificato (`sslmode=verify-full`, `channelBinding=require`) e usa al massimo 3 connessioni senza tenerne aperte a riposo, così Neon si spegne quando non è usato.
3. Al primo avvio Flyway crea lo schema. Verificare Swagger UI, un `POST /jobs/pdf` e il relativo `GET` dopo un riavvio del servizio.

`neon.ts` descrive la configurazione Neon come codice e `package.json` contiene solo le librerie lette dalla CLI `neon` (`@neon/config`, `@neon/env`): non entrano nella build Maven né nell'immagine Docker. Dalla radice del repository, dopo `npm install` e `neon login`, `neon deploy` scrive in `.env.local` (escluso da Git) `DATABASE_URL` e `DATABASE_URL_UNPOOLED`. Da un PC con browser `psql -h pg.neon.tech` permette di collegarsi senza password per controllare le tabelle.

## Verifiche

```bash
./mvnw test
```

Il repository contiene 66 test: `JobServiceTest` (20 esecuzioni, Mockito), `JobControllerTest` (23, `@WebMvcTest`, service mockato), `PdfJobProcessorTest` (3), `ImageJobProcessorTest` (4), `AudioJobProcessorTest` (2), `ProcessorRegistryTest` (3), `JobWorkerTest` (1), `JobServiceIntegrationTest` (3), `JobWorkerIntegrationTest` (6) e `contextLoads` (1); gli ultimi tre gruppi richiedono PostgreSQL. Tutti sono passati il 24 dicembre 2026 con un PostgreSQL 16 locale. La verifica manuale di creazione/persistenza è documentata.

## Principi

- Piccoli vertical slice funzionanti.
- Una sola attività importante in corso.
- Niente infrastruttura introdotta solo per curriculum.
- Il database persiste lo stato; il client parla con il backend, mai direttamente con il database.
- API, worker, queue e realtime channel hanno responsabilità distinte.
- Ogni nuova tecnologia deve risolvere un problema già visibile nel progetto.

## Stato

**v0.1.0 completata — creazione e lettura del Job, ciclo asincrono fino a `COMPLETED`/`FAILED` con processor simulato, Swagger UI e deploy su Render (database su Neon) implementati.**

Prossimo passo, da valutare: recuperare i job rimasti in `CREATED` o `PROCESSING` dopo un riavvio.

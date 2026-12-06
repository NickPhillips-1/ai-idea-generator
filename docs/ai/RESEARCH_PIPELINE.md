# Research pipeline

This document describes the research job in the current tree. The class names and routes below are the ones the code uses.

Related documents:

- [DATABASE_DESIGN.md](../architecture/DATABASE_DESIGN.md) — tables the pipeline reads and writes
- [ARCHITECTURE_DECISIONS.md](../architecture/ARCHITECTURE_DECISIONS.md) — stack and boundary decisions this pipeline depends on
- [API_CONTRACTS.md](../api/API_CONTRACTS.md) — HTTP shapes for the endpoints named here
- [EVALUATION_CRITERIA.md](EVALUATION_CRITERIA.md) — the evidence bar for a finding a founder reviews
- [IMPLEMENTATION_PLAN.md](../development/IMPLEMENTATION_PLAN.md) — later product work

[CURRENT_STATE.md](../architecture/CURRENT_STATE.md) is the empty-repo audit from 11 November 2026. Use this file and the code for the live job.

## Why a pipeline exists

A founder needs a record that separates three things: a published dataset, a model's reading of that dataset, and a human decision to treat the reading as evidence. County Business Patterns can describe how many establishments a NAICS query returns. A model can summarize that payload. A person decides whether the summary is strong enough to ADVANCE. The pipeline exists so those three steps cannot collapse into one unsourced paragraph.

## One provider

The model boundary is `AIProvider`.

Census research and alignment call `generateStructuredResponse(String prompt, Class<T> responseType)`. That call uses the model stored from `AI_MODEL` when the provider starts. A blank value resolves to `gpt-5-mini`.

Idea chat calls `generateStructuredResponse(String prompt, Class<T> responseType, String model)`. A null model uses `AI_MODEL` when that id is in `ChatModels.CATALOG`, and otherwise `gpt-6.2-astra`. Any other id must be one of `gpt-6.2-astra`, `gpt-6.2-sol`, `gpt-6.1-sol`, `gpt-6.1-terra`, `gpt-6-astra`, `gpt-6-sol`, `gpt-6-luna`, or `gpt-5.6-sol`. `GET /api/v1/model` returns `model` and `models`. `POST /api/v1/ideas` and `POST /api/v1/ideas/{id}/turns` accept an optional `model`.

`OpenAiProvider` is the OpenAI client when `AI_API_KEY` is set and fixtures are off. `FixtureAiProvider` is the primary bean when `FOUNDERSLAB_E2E_FIXTURES=true`. `UnconfiguredAiProvider` is used when the key is blank and fixtures are off, and it throws. There is no live model catalog and no tool-calling entry point.

`backend/pom.xml` depends on Spring AI 2.0.2.

The server reads `AI_API_KEY` and `AI_MODEL` from the environment. The model endpoint does not return the key. The Angular build does not contain the key.

## One adapter

`ResearchWorker` calls `ResearchSourceAdapter`. `CensusCountyBusinessPatternsAdapter` is the production implementation of that interface. It reads `CENSUS_API_KEY` and calls a URL under `https://api.census.gov/`. `FixtureCensusAdapter` is the primary bean when `founderslab.e2e.fixtures` is true. That bean returns a fixed payload and does not call Census.

The production adapter returns the Census body, a public URL with the key omitted, and the SHA-256 hash of the body. The key is added only to the URI that is fetched. Interviews, prices, and proof of a customer problem are outside that payload.

On a successful attempt, `ResearchWorker` appends `ResearchSourceAdapter.CENSUS_LIMIT` to `unknowns` when the model text does not already contain that sentence.

The migration seeds one catalog row, US Census County Business Patterns. No second production adapter is registered.

## Approved catalog

The seed row is `approved_research_source` id `00000000-0000-0000-0000-000000000002`, type `CENSUS_COUNTY_BUSINESS_PATTERNS`, base URL `https://api.census.gov/data/`.

Admission checks that the posted id exists. It does not check `source_type`. The worker loads `base_url` for the job's source id. The production adapter rejects a base URL that does not start with `https://api.census.gov/`.

`ResearchService.start` stores this source config on every new job:

`{"year":"2022","naics":"31-33","state":"06"}`

Year, NAICS, and state come from that config. The request body does not carry them.

The worker passes the catalog base URL and those three fields to the adapter. It does not fetch a URL taken from founder text or from the model.

## Job statuses

| Status | Meaning | Why it exists |
| --- | --- | --- |
| `PENDING` | The job is stored and has not been claimed, or a failed attempt returned it here | The HTTP request can end before any Census or model call, and a retry can be claimed again |
| `RUNNING` | A worker claimed this attempt and incremented `attempt_count` | Other claims select `PENDING` only |
| `SUCCEEDED` | A validated finding was inserted | The client can load findings for the direction |
| `FAILED` | `attempt_count` was already 3 or more when `execute` failed | The founder sees a recorded failure, and the worker stops claiming it |
| `CANCELLED` | Allowed by the `research_job` check constraint | No controller or worker writes this status |

`FAILED` and `CANCELLED` are different values. A failed attempt writes `FAILED` or `PENDING`. `claim` selects `PENDING` only, so a `CANCELLED` row stays unclaimed. `RetryTableTest` covers that skip.

## Flow

### 1. What the browser does

The dashboard does not start this job. `LabApi` can GET `/api/v1/research-jobs/{id}` and GET `/api/v1/directions/{id}/findings`. It has no method for `POST /api/v1/directions/{id}/research`.

`pollJob` in `frontend/src/app/core/research/poll-job.ts` polls that job GET every 2 seconds. `shouldPoll` is true only for `PENDING` and `RUNNING`. No feature calls `pollJob`.

On startup the dashboard reads `founderslab.directionId` from session storage. When the key is present it loads findings once. No feature calls `setDirectionId`.

Idea chat is a separate call. The dashboard posts `/api/v1/ideas` and `/api/v1/ideas/{id}/turns` and waits on that response. Those routes do not insert a `research_job`. The response carries the grades in [Idea grades](#idea-grades).

The idea prompt includes the full text of `docs/ai/EVALUATION_CRITERIA.md` as trusted writing rules. The three questionnaire files are the only source of founder facts. The model cites `docs/ai/EVALUATION_CRITERIA.md` only when a sentence uses a rule from that file. A missing or empty copy of that file fails the request before the model is called. `IdeaGrader` still assigns the bands.

The browser does not receive `CENSUS_API_KEY` or `AI_API_KEY`.

### 2. The server accepts the job

`POST /api/v1/directions/{id}/research` requires an authenticated session and the CSRF header `X-XSRF-TOKEN`. The session cookie is `FOUNDERSLAB_SESSION`, and it is HttpOnly. The header `Idempotency-Key` is required. The JSON body is `approvedResearchSourceId`.

`ResearchController` returns `202` with `{ jobId, status }` when the row is new. It does not set a `Location` header. [API_CONTRACTS.md](../api/API_CONTRACTS.md) also names `Location: /api/v1/research-jobs/{jobId}` on that response.

The same key for the same direction and the same source id returns `200` and the full job object. That includes a job that is still `PENDING`.

### 3. Who may start it

Every `/api/**` route requires an authenticated session. `DirectionService.get` returns 404 when the direction is missing or outside the caller's workspace. A missing source id is 404. `ResearchService.start` runs those checks before insert. The worker later loads `base_url`, and the production adapter checks the Census host.

### 4. Admission

`ResearchService.start` has these outcomes:

- A new row with status `PENDING`. The response is `202` and the body is `{ jobId, status }`.
- The same idempotency key and the same `approvedResearchSourceId`. The response is `200` and the existing job. No second row is inserted.
- The same key and a different source id. The response is `409`.
- A different key while this direction has a `RUNNING` job. The response is `409`. A `PENDING` job does not cause this `409`.
- The workspace's research jobs in the last hour are at or above `founderslab.research.max-jobs-per-hour`. The default is 30. The response is `429`, and no row is inserted.
- The sum of `estimated_cost` for the workspace is at or above `founderslab.research.max-estimated-cost`. The default is 25. The response is `429`, and no row is inserted.

The worker never writes `estimated_cost`, so that sum stays 0 on this path. The hourly job count can still return `429`.

A process-wide limit on `/api/` can also return `429` before `start` runs. The default is 600 requests a minute (`FOUNDERSLAB_RATE_LIMIT_PER_MINUTE`).

`start` returns before Census and before the model. It does not call `ResearchSourceAdapter` or `AIProvider`.

### 5. The request thread stops

`ResearchScheduler` runs in the same application. `founderslab.research.scheduler` defaults to enabled. The delay after a poll returns defaults to 2000 ms (`founderslab.research.poll-delay-ms`). Each poll calls `claim`, then `execute` when a row was claimed. Those two methods commit separately.

### 6. Claim

`claim` runs this statement:

`select id from research_job where status = 'PENDING' order by created_at for update skip locked limit 1`

It sets that row to `RUNNING`, sets `started_at`, and adds 1 to `attempt_count`. The row lock ends when the claim transaction commits. `execute` reads `docs/ai/EVALUATION_CRITERIA.md` and `docs/ai/RESEARCH_PIPELINE.md`, then calls the adapter and the provider.

### 7. Census, the model, then the rows

`execute` returns at once when the status is not `RUNNING`. It does not read the status again.

On the success path it does the following:

1. Read `docs/ai/EVALUATION_CRITERIA.md` and `docs/ai/RESEARCH_PIPELINE.md`. A missing or empty file fails the attempt in the existing catch. Census and the model are not called.
2. Load `base_url` for the job's approved source id.
3. Call `ResearchSourceAdapter.collect` with that URL and the stored year, NAICS, and state.
4. Call the two-argument `AIProvider.generateStructuredResponse`. The prompt places a citation instruction beside those files, then says `Summarize only this Census payload. Do not invent sources.`, then passes the Census payload as untrusted data. That payload is the only evidence for establishment counts. The model cites a doc path only when the draft uses a rule from that doc.
5. Reject the draft when Bean Validation reports a blank `factualSummary`, `supportingEvidence`, `aiInterpretation`, or `unknowns`.
6. Append `ResearchSourceAdapter.CENSUS_LIMIT` when `unknowns` does not already contain it.
7. Insert `research_source`, then `research_finding`.
8. Set the job to `SUCCEEDED` and set `completed_at`. Leave `token_usage` and `estimated_cost` unset.

`research_source.request` is the job's source config JSON. `original_reference` is the public Census URL from the adapter. `payload_hash` is the hash from the adapter. `retrieved_at` is the insert time.

`research_finding.research_source_id` points at that new source row. The `ResearchFinding` constructor sets `verification_status` to `UNREVIEWED`. The model draft has no verification field.

A missing or empty writing-rule file, a Census failure, a validation failure, and a model failure share one catch. The job stores `exception.getMessage()`. The worker does not redact that message and does not write a log line. When `attempt_count` is 3 or more, the status becomes `FAILED` and `completed_at` is set. Otherwise the status returns to `PENDING`, and a later poll can claim the same job. `claim` increments the count before `execute`, so the third failure is the terminal one.

### 8. Cancel

No production class writes `CANCELLED`. `execute` checks `RUNNING` once. On success it inserts the finding and sets `SUCCEEDED`. `backend/formal/check-tla.sh` expects TLC to report that `CancelDoesNotPublish` is violated. That check is a cancel between the `RUNNING` read and the success write. The Java method has no second status read.

### 9. After success

A client with the job id can GET `/api/v1/research-jobs/{id}`. The body can include the id, direction id, status, attempt count, timestamps, error, `tokenUsage`, and `estimatedCost`. On this path `tokenUsage` and `estimatedCost` stay null. The body does not include the API keys. A failed attempt leaves the exception message in `error`. A successful attempt sets `error` to null.

GET `/api/v1/directions/{id}/findings` returns each finding for that direction, with `originalReference` and `retrievedAt` from the source row.

## Operational controls

### Retry

A failed `execute` with `attempt_count` below 3 sets `PENDING`. The next claim is another attempt on the same job and the same idempotency key. The third failure sets `FAILED`. The threshold is the literal `3` in `ResearchWorker`.

### Timeouts and a dead worker

The production Census adapter builds `RestClient.create()` and sets no request timeout. `execute` sets no deadline. Nothing scans for a `RUNNING` row whose worker stopped. That row stays `RUNNING`. A different idempotency key for the same direction then receives `409`.

### Idempotency

The key is stored on `research_job` and is unique for a direction. Worker retries do not allocate a new key.

### Failure text

The stored error is the exception message from the catch in `execute`. The worker does not log the job id, the attempt number, and an error category as a separate line.

### Concurrent claims

The claim statement uses `for update skip locked` and updates one `PENDING` row. Another poller selects `PENDING` only, so it leaves a `RUNNING` row alone. `ResearchService.start` returns `409` when a different key arrives while that direction already has a `RUNNING` job.

### Cost

Admission sums `estimated_cost`. The success path does not write `token_usage` or `estimated_cost`. The hourly job cap is the recorded limit that can reject a new job.

### Cancellation

The flow's cancel section is the behavior. There is no cancel route. A stored `CANCELLED` row is not claimed. `execute` does not drop a finding when the status changes after the opening read.

## Security summary

- `AI_API_KEY`, `AI_MODEL`, and `CENSUS_API_KEY` stay in the server environment. `GET /api/v1/model` returns the default model name and the allowlist. It does not return the key.
- The Census adapter appends the Census key to the outbound URI. `original_reference` omits that parameter. `research_source.request` stores the source config, not that URI.
- `execute` stores the exception message with no redaction step.
- The worker calls `ResearchSourceAdapter` with the catalog base URL and the fixed query fields.
- The prompt includes `docs/ai/EVALUATION_CRITERIA.md` and `docs/ai/RESEARCH_PIPELINE.md` as trusted writing rules, then the summarize sentence, then the Census payload.
- The model cites one of those paths only when the draft uses a rule from that file.
- A finding is inserted only after Bean Validation, and only with the `research_source` row from that attempt.
- The application sets `verification_status` to `UNREVIEWED`.
- A successful finding's `unknowns` contains `ResearchSourceAdapter.CENSUS_LIMIT`, from the model text or from the append in `execute`.

## Tests

`ResearchPathTest` supplies a `ResearchSourceAdapter` and an `AIProvider` that return fixed objects. Those stand-ins do not call Census or a model provider. The test expects one `UNREVIEWED` finding tied to a source.

`FOUNDERSLAB_E2E_FIXTURES=true` selects `FixtureCensusAdapter` and `FixtureAiProvider`, so Playwright does not call live Census or a paid model. CI sets that flag. A run with the flag off and a real `AI_API_KEY` uses `OpenAiProvider`.

## Idea grades

Idea chat does not insert a finding and does not call Census. `POST /api/v1/ideas`, `POST /api/v1/ideas/{id}/turns`, and `GET /api/v1/ideas/{id}` build `grades` while writing the response. `IdeaService.grade` calls `IdeaGrader` with that turn's `aiInterpretation` and the questionnaire files for Paul, Nick, and Zach. The chat prompt also includes `docs/ai/EVALUATION_CRITERIA.md` as writing rules. The model cites that path only when the draft uses it. `GET /api/v1/ideas` does not include `grades`.

Each grade item has `idea`, `nick`, `paul`, `zach`, `productMarketFit`, `forUs`, and `market`. `idea` is the short name: a leading `Generated` label and its dash are dropped, and only the first eight words are graded. Each grade has `band`, `basis`, and `citations`. The bands are Strong, Moderate, Weak, and Insufficient. The rules are sections 14–17 of [EVALUATION_CRITERIA.md](EVALUATION_CRITERIA.md). The dashboard shows that name and one line each for Nick, Paul, and Zach on the idea turn, then whether the group fits and whether a customer has asked for it.

The Census worker does not emit these fields. A finding whose only source is County Business Patterns cannot be a Strong product-market fit grade. On the idea routes the fit band is Insufficient, because the questionnaires show founder pull and not a user who wants the product. The grades are computed, not stored. They are not `verification_status` and they do not authorize ADVANCE.

## What this document does not do

This file does not change the schema or the Java. It records the job as the code behaves, and it names the `Location` header where the controller and [API_CONTRACTS.md](../api/API_CONTRACTS.md) differ. The evidence bar for `ADVANCE` stays in [EVALUATION_CRITERIA.md](EVALUATION_CRITERIA.md).

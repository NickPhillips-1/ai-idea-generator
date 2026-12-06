# API contracts

Human-readable HTTP contract for Founders. The springdoc document at `/v3/api-docs` is the generated client source. Where this file and the running controllers disagree, the notes in [Document boundary](#document-boundary) record the code.

The first implementation covers session, questionnaires, alignment generation, directions, research jobs, findings, and the phase 6 opportunity, product, and decision routes that have controllers. Routes named below that have no controller are still contract-only.

Related documents:

- [Target architecture](../architecture/TARGET_ARCHITECTURE.md)
- [Database design](../architecture/DATABASE_DESIGN.md)
- [Architecture decisions](../architecture/ARCHITECTURE_DECISIONS.md)
- [Research pipeline](../ai/RESEARCH_PIPELINE.md)
- [Implementation plan](../development/IMPLEMENTATION_PLAN.md)

The Angular client must be generated from the springdoc document that matches this contract. Hand-copied TypeScript types are not the client.

## Conventions

- Base path: `/api/v1`. The logout path is the exception and is documented under Session.
- JSON field names are camelCase. Path, query, and header names are the literal strings in each route.
- Identifiers are UUID strings.
- Timestamps are ISO-8601 strings in UTC (`2026-11-11T12:00:00Z`). A timestamp that has not happened yet is JSON `null`.
- Request and response bodies are `application/json`.
- Every `/api/v1` read and write is limited to the caller's workspace. An id that is missing, or that belongs to another workspace, is `404`. The research-source catalog exception is stated on that route: a source that exists and is outside the caller's catalog is `403`. An idea chat is narrower still: a chat stored by another founder is `404`, including a founder in the same workspace.
- Enum values that are not in the set named for that field are `400`, with a `fieldErrors` entry for that field.
- A required string that is missing or blank after trimming is `400`, with a `fieldErrors` entry for that field.
- No response in this contract includes `source_config`, provider credentials, or raw API keys.

## Authentication

Spring Security is authoritative for authentication and authorization. A founder signs in with a username and password. The login request is form-encoded, not JSON, and it is the one `/api/v1` route that is not a JSON resource.

Session cookie:

- The browser stores the session in an HttpOnly, Secure, `SameSite=Lax` cookie.
- Script cannot read that cookie.
- Clients send it by including credentials on every request (`credentials: include`, Angular `withCredentials: true`).
- This contract does not name the session cookie. The configured Spring Security cookie name is the name the browser sends.

CSRF:

- Spring Security issues a readable cookie named `XSRF-TOKEN`.
- Every mutating request sends that value in the header `X-XSRF-TOKEN`.
- Mutating methods in this contract are `POST` and `PATCH`, including `POST /logout`.
- `GET` does not send the CSRF header.
- A missing or invalid CSRF token on a mutating request is `403`.

Authorization, evaluated by Spring Security:

| Condition | Status |
| --- | --- |
| No session | `401` |
| The username or password is wrong | `401` |
| The account is not a `workspace_member` | `403` |
| Mutating request without a valid `X-XSRF-TOKEN` | `403` |

`401` means there is no session, or the username and password did not match. `403` means a session exists and Spring Security rejected the caller or the CSRF token. Clients do not send a bearer token. A bearer token is not a substitute for the session cookie.

## Status codes

| Code | Meaning in this contract |
| --- | --- |
| `200` | The read succeeded, or an idempotency replay returned the job that already existed. |
| `201` | A resource was created. The body is that new resource. `Location` is the GET path of the new resource. |
| `202` | A new research job was accepted. Used only when `POST /api/v1/directions/{id}/research` creates a job. |
| `204` | Login or logout succeeded. No body. |
| `400` | The request is malformed: bad JSON, a missing `Idempotency-Key`, a query value outside its range, or a value outside an enum. |
| `401` | No session, or the username and password did not match. |
| `403` | The account is not a `workspace_member`, or the CSRF token is missing or invalid. |
| `404` | The resource is missing, or it is not visible in the caller's workspace. |
| `409` | Optimistic-lock version conflict, idempotency key reused with a different body, or a different key while a research job for that direction is `RUNNING`. |
| `422` | The JSON is well formed and fails a domain rule. Questionnaire answers do not satisfy the template, or alignment generation represents fewer than two distinct founders. |
| `429` | The process-wide `/api/` request rate was exceeded, or the founder exceeded the research rate or the research cost cap. |

## Error body

`@RestControllerAdvice` renders this JSON body for `400`, `401`, `403`, `404`, `409`, `422`, and `429`:

| Field | Type | Rule |
| --- | --- | --- |
| `timestamp` | string | ISO-8601 UTC time of the error |
| `status` | integer | The HTTP status code |
| `error` | string | The HTTP reason phrase for that status |
| `message` | string | One human-readable sentence. No secrets, cookie values, or API keys |
| `path` | string | The request path, without the query string |
| `fieldErrors` | array | Always present. Empty when the error is not tied to a field |

Each `fieldErrors` element:

| Field | Type | Rule |
| --- | --- | --- |
| `field` | string | Request field, query parameter, header name, or answer path such as `answers.industry` |
| `message` | string | Why that field failed |

Shape:

```json
{
  "timestamp": "2026-11-11T12:00:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Answers do not satisfy the template.",
  "path": "/api/v1/questionnaires",
  "fieldErrors": [
    { "field": "answers.industry", "message": "required" }
  ]
}
```

`409` and `429` use the same object. Their `fieldErrors` array is empty unless a specific field is named in the route. The body still carries no key material and no provider payload.

Every path under `/api/` shares one process-wide limit. The window is one minute. Exceeding it is `429`, with `Retry-After` set to the seconds left in that window. The message is `The request rate for this server has been reached.` The default limit is 600 requests per minute and `FOUNDERSLAB_RATE_LIMIT_PER_MINUTE` overrides it. Each running process keeps its own window. Research start still applies the workspace research rate and the research cost cap after this check. Those two rejections are also `429` and do not set `Retry-After`.

## Collections

A collection that can grow accepts:

| Query | Type | Rule |
| --- | --- | --- |
| `limit` | integer | Default `20`. Minimum `1`. Maximum `100`. Outside that range is `400` on field `limit`. |
| `offset` | integer | Default `0`. Minimum `0`. A negative value is `400` on field `offset`. |
| `sort` | string | `field,asc` or `field,desc`. One field. An unknown field or a missing direction is `400` on field `sort`. |
| filters | named per route | Exact match. A filter that is not named on that route is `400`. |

Page body:

| Field | Type | Rule |
| --- | --- | --- |
| `items` | array | The page, possibly empty |
| `limit` | integer | The limit that was applied |
| `offset` | integer | The offset that was applied |
| `total` | integer | The count of matching rows before limit and offset |

An offset past the end is `200` with `items: []` and the real `total`. `GET /api/v1/founders` is a workspace member list and does not use this envelope. Every other collection in this document does.

Default sort, when `sort` is omitted:

| Collection | Default |
| --- | --- |
| Questionnaires | `createdAt,desc` |
| Alignments | `createdAt,desc` |
| Directions | `createdAt,desc` |
| Findings | `retrievedAt,desc` |
| Opportunities | `createdAt,desc` |
| Products | `createdAt,desc` |
| Decisions | `createdAt,asc` |

Allowed `sort` fields are listed on each route. Decisions default to ascending `createdAt` so an append-only history reads in order. Clients may pass `createdAt,desc`.

## Shared enums

| Name | Values |
| --- | --- |
| Questionnaire `status` | `DRAFT`, `SUBMITTED` |
| Alignment `status` | `DRAFT`, `READY` |
| Direction `origin` | `AI`, `FOUNDER`, `EXTERNAL` |
| Direction `status` | `DRAFT`, `ACTIVE`, `ARCHIVED` |
| Research job `status` | `PENDING`, `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELLED` |
| Finding `verificationStatus` | `UNREVIEWED`, `CONFIRMED`, `REJECTED` |
| Opportunity `businessType` | `PHYSICAL_PRODUCT`, `SERVICE`, `SOFTWARE`, `OTHER` |
| Opportunity `status` | `DRAFT`, `UNDER_REVIEW`, `ADVANCED`, `ARCHIVED` |
| Decision `decision` | `ADVANCE`, `INVESTIGATE`, `REDESIGN`, `ARCHIVE` |

`PHYSICAL_PRODUCT` is the default `businessType` when the field is omitted. `POST /api/v1/alignments/generate` persists `READY` only. The table also allows `DRAFT` for an alignment that does not yet have its explanation. This contract does not expose a route that creates a `DRAFT` alignment.

## Session

### `GET /api/v1/session`

Requires a session. No CSRF header.

`200` body:

| Field | Type | Rule |
| --- | --- | --- |
| `founderId` | uuid | The caller's founder id |
| `email` | string | The founder's email |
| `name` | string | Display name |
| `workspaceId` | uuid | The caller's workspace |
| `role` | string | The caller's `workspace_member` role in that workspace |
| `pictureUrl` | string | Omitted. Password login does not supply a profile image |

`401` when there is no session. The error body is the object in [Error body](#error-body).

### `POST /api/v1/login`

Spring Security form login. Body is `application/x-www-form-urlencoded` with fields `username` and `password`. CSRF header required. Credentials included.

`204` with no body. The response sets the session cookie.

`401` with the error body when the username or password does not match an account. A missing or invalid CSRF token is `403`.

### `POST /logout`

Spring Security logout. This path is not under `/api/v1`.

CSRF header required. Credentials included. Spring Security clears the session.

`204` with no body.

A missing or invalid CSRF token is `403` with the error body. Spring Security remains authoritative for the logout processing URL.

## Founders (slice)

Unimplemented. Workspace members of the caller's workspace only.

### `GET /api/v1/founders`

`200` body: a JSON array. Each element:

| Field | Type |
| --- | --- |
| `id` | uuid |
| `name` | string |
| `email` | string |

The array is every member of the caller's workspace. It is not the page envelope. No query parameters.

### `GET /api/v1/founders/{id}`

`200` founder profile:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `name` | string | |
| `email` | string | |
| `role` | string | That member's `workspace_member` role in the caller's workspace |

`404` when `{id}` is not a member of the caller's workspace.

## Questionnaires (slice)

Unimplemented. Resource name: `/api/v1/questionnaires`.

A founder may have a `DRAFT`. This slice does not create drafts. `POST` creates a submitted questionnaire so the milestone stays small. A later milestone may add draft create and update on this same resource name. The collection path stays `/api/v1/questionnaires`.

The founder is the authenticated session. The body does not contain `founderId`.

### `POST /api/v1/questionnaires`

CSRF required.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `templateId` | uuid | Required. Unknown template is `404`. |
| `answers` | object | Required JSON object. Keys are template field ids. |

`201` when `answers` satisfy the template. The questionnaire `status` is `SUBMITTED`. `Location` is `/api/v1/questionnaires/{id}`.

`422` when `answers` do not satisfy the template. `fieldErrors` names each failing answer path (`answers.<fieldId>`). No questionnaire is created.

Response body:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `founderId` | uuid | The session founder |
| `templateId` | uuid | |
| `templateVersion` | integer | The template version applied at submit time |
| `status` | enum | `SUBMITTED` for this slice |
| `answers` | object | The submitted answers |
| `submittedAt` | timestamp | Set when status is `SUBMITTED` |
| `createdAt` | timestamp | |
| `updatedAt` | timestamp | |

### `GET /api/v1/questionnaires`

Query: `founderId` (optional uuid), `limit`, `offset`, `sort`.

Allowed sort fields: `createdAt`, `updatedAt`, `submittedAt`.

`200` page of the questionnaire object above. Rows are limited to the caller's workspace. When `founderId` is set, the page is limited to that founder. `404` when `founderId` is not a member of the caller's workspace.

### `GET /api/v1/questionnaires/{id}`

`200` with the questionnaire object above.

`404` when the id is missing or outside the caller's workspace.

## Alignments (slice)

Unimplemented. An alignment is a workspace-scoped comparison of submitted questionnaires. `aiExplanation` is model text. It is an explanation, not a verified fact.

### `GET /api/v1/alignments`

Query: `limit`, `offset`, `sort`. No other filters.

Allowed sort fields: `createdAt`.

`200` page. Each item uses the alignment object below. The page contains alignments for the caller's workspace.

### `POST /api/v1/alignments/generate`

CSRF required.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `questionnaireIds` | uuid[] | Required. Each id must be a questionnaire in the caller's workspace. |

`201` alignment. `Location` is `/api/v1/alignments/{id}`.

`422` when the ids represent fewer than two distinct founders. Duplicate ids and two questionnaires from the same founder do not count as two founders. `fieldErrors` contains `{ "field": "questionnaireIds", "message": "At least two distinct founders are required." }`. No alignment is created.

`404` when any id is missing or outside the caller's workspace.

Response body:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `status` | enum | `READY` |
| `participatingFounderIds` | uuid[] | Distinct founders represented by the questionnaires |
| `questionnaireIds` | uuid[] | The questionnaires that were compared |
| `sharedInterests` | string[] | |
| `complementarySkills` | string[] | |
| `aiExplanation` | string | Explanation produced by the model. Not a verified fact |
| `createdAt` | timestamp | |

The list item on `GET /api/v1/alignments` is this same object. `sharedInterests` and `complementarySkills` are JSON arrays of strings stored in the `shared_interests` and `complementary_skills` jsonb columns.

## Directions (slice)

Unimplemented.

Direction object:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `alignmentId` | uuid | The alignment this direction came from |
| `title` | string | |
| `description` | string | |
| `origin` | enum | `AI`, `FOUNDER`, or `EXTERNAL` |
| `status` | enum | `DRAFT`, `ACTIVE`, or `ARCHIVED` |
| `version` | integer | Optimistic-lock version. Starts at `1`. |
| `createdAt` | timestamp | |
| `updatedAt` | timestamp | |

### `GET /api/v1/directions`

Query: `status`, `origin`, `limit`, `offset`, `sort`.

`status` and `origin` are optional exact-match filters.

Allowed sort fields: `createdAt`, `updatedAt`, `title`, `status`.

`200` page of direction objects in the caller's workspace.

### `POST /api/v1/directions`

CSRF required.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `alignmentId` | uuid | Required. Must be an alignment in the caller's workspace. |
| `title` | string | Required, non-blank |
| `description` | string | Required, non-blank |
| `origin` | enum | Required. `AI`, `FOUNDER`, or `EXTERNAL` |

The body does not set `status` or `version`. The created direction has `status` `DRAFT` and `version` `1`.

`201` with the direction object. `Location` is `/api/v1/directions/{id}`.

`404` when `alignmentId` is missing or outside the caller's workspace.

### `GET /api/v1/directions/{id}`

`200` with the direction object.

`404` when the id is missing or outside the caller's workspace.

### `PATCH /api/v1/directions/{id}`

CSRF required.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `title` | string | Optional. When present, non-blank. Omitted means unchanged. |
| `description` | string | Optional. When present, non-blank. Omitted means unchanged. |
| `status` | enum | Optional. `DRAFT`, `ACTIVE`, or `ARCHIVED`. Omitted means unchanged. |
| `version` | integer | Required. The version the client last read. |

`200` with the updated direction. A successful patch increments `version` by `1`.

`409` when `version` does not match the stored version. `fieldErrors` is empty. The message states that the direction version conflicts. The body is the error object, not the direction. The client reloads `GET /api/v1/directions/{id}`.

`404` when the direction is missing or outside the caller's workspace.

`400` when `version` is missing, or when a present field fails its type or enum rule.

## Research (slice)

Unimplemented. Job creation is asynchronous. Findings are records retrieved for a direction. `aiInterpretation` is model text, not a verified fact. Responses never include `source_config` or raw API keys.

### `POST /api/v1/ideas`

CSRF required. Signed-in founders only.

The dashboard composer uses this route to start a chat. The founder types a steer. The model digests the stored questionnaires for Paul, Nick, and Zach and generates business ideas that fit that steer. Those questionnaires are the only factual source. On success it stores that chat and its first turn for the signed-in founder. It does not create a direction, a research job, or a finding, and it does not call Census.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `prompt` | string | Required, non-blank, at most 1000 characters |
| `model` | string | Optional. Omitted or JSON `null` uses the same default as `GET /api/v1/model` `model`. Present and blank or whitespace is `400`. Present and not in `GET /api/v1/model` `models` is `400`. |

`200` with the chat body below.

`400` when `prompt` is missing, blank, or longer than 1000 characters, or when `model` is present but blank, whitespace, or not in the allowlist. The `model` failure names field `model`. `422` when a founder questionnaire cannot be read, the model is not configured, the call fails or runs too long to finish, or its response fails validation. That failure uses the message `The model could not research that idea.` when the provider fails. The body is the error object. It does not include `AI_API_KEY` or a filesystem path. A failed request is not stored. Idea chat stays on the request thread. This route does not add a cost cap or an async job.

### `POST /api/v1/ideas/{id}/turns`

CSRF required. Signed-in founders only.

Appends one turn to the signed-in founder's chat. The model receives the earlier turns in that chat as conversation, then this steer. A follow-up can ask for more ideas or narrow them. The questionnaires for Paul, Nick, and Zach remain the only factual source. The chat `prompt` stays the first message. A follow-up does not create a second chat.

Request body: the same `prompt` and optional `model` fields as `POST /api/v1/ideas`. A follow-up may name a different allowlisted model. Earlier turns stay on the model that wrote them. The prompt sent to the model includes earlier turns as conversation and does not include those turns' model ids.

`200` with the chat body below. `turns` includes the new turn last.

`400` when `prompt` is missing, blank, or longer than 1000 characters, or when `model` is present but blank, whitespace, or not in the allowlist. The `model` failure names field `model`. `422` when a founder questionnaire cannot be read, the model is not configured, the call fails or runs too long to finish, or its response fails validation. The body is the error object. It does not include `AI_API_KEY` or a filesystem path. A failed request does not append a turn.

`404` when the id is missing, or the chat belongs to another founder. Nothing is stored. A chat owned by another founder is not distinguishable from a missing id.

Chat body for `POST /api/v1/ideas`, `POST /api/v1/ideas/{id}/turns`, and `GET /api/v1/ideas/{id}`:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | The stored chat |
| `prompt` | string | The first message, after trimming. Later turns do not change it |
| `createdAt` | timestamp | When the chat was stored |
| `turns` | array | Oldest first. One entry per stored ask |

Turn:

| Field | Type | Rule |
| --- | --- | --- |
| `prompt` | string | That ask, after trimming |
| `createdAt` | timestamp | When that turn was stored |
| `factualSummary` | string | Questionnaire facts the ideas use |
| `supportingEvidence` | string | The questionnaire passages those facts come from |
| `aiInterpretation` | string | The generated business ideas, labeled as generated. Not a verified fact |
| `unknowns` | string | What the questionnaires do not establish |
| `model` | string | Required. The allowlisted id stored for that turn |
| `grades` | array | One entry per generated idea in that turn. Computed when the response is built. Not stored. Not `verification_status`. Does not authorize `ADVANCE` |

Each grade:

| Field | Type | Rule |
| --- | --- | --- |
| `idea` | string | The graded name. A line that starts with `Idea:` is one entry. A leading `Generated` label and its dash are dropped, and the name is the first eight words of that line. When the interpretation has no such line, the name is the first eight words of the whole interpretation |
| `nick` | grade | Fit to Nick's questionnaire |
| `paul` | grade | Fit to Paul's questionnaire |
| `zach` | grade | Fit to Zach's questionnaire |
| `productMarketFit` | grade | Evidence that a specific user wants this. Questionnaire-only chat is `Insufficient` |
| `forUs` | grade | Fit for Nick, Paul, and Zach together. One founder does not make this `Strong` or `Moderate`. A `Weak` founder band keeps it `Weak` |
| `market` | grade | Sourced market structure. Questionnaire-only chat is `Insufficient`. This does not change `productMarketFit` |

A founder grade:

| Field | Type | Rule |
| --- | --- | --- |
| `band` | string | `Strong`, `Moderate`, `Weak`, or `Insufficient` |
| `basis` | string | Why that band was chosen |
| `citations` | string[] | Short excerpts from the questionnaire answers the band used. Empty when the band does not rest on an answer |

`Insufficient` means unknown, not zero. A file with no confirmed answers, including a file that is only the placeholder `Testing`, is `Insufficient`. Zach's file is a real answer. Census establishment counts are not an input to these grades. The idea routes do not call Census. `productMarketFit` stays `Insufficient` on this route because the questionnaires do not show that a customer wants the product. `market` stays `Insufficient` on this route because the chat has no sourced market structure. Questionnaires are not that structure. The model does not choose `band`. `GET /api/v1/ideas` summaries still omit `grades`. Reading a chat returns `422` when a questionnaire file cannot be read, same as generation.

### `GET /api/v1/ideas`

Signed-in founders only. No CSRF header.

Returns the signed-in founder's chats, newest first. A founder with no chats gets `200` with `items` empty and `total` `0`. A chat stored by another founder is absent.

`200` page:

| Field | Type | Rule |
| --- | --- | --- |
| `items` | array | Newest first. Each item is a summary |
| `limit` | integer | The number of items in this page |
| `offset` | integer | `0` |
| `total` | integer | The number of chats for this founder |

Summary:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `prompt` | string | The first message in the chat |
| `createdAt` | timestamp | |

The summary does not include `turns`, `grades`, `factualSummary`, `supportingEvidence`, `aiInterpretation`, or `unknowns`.

### `GET /api/v1/ideas/{id}`

Signed-in founders only. No CSRF header.

`200` with the chat body above, including every turn, oldest first.

`404` when the id is missing, or the chat belongs to another founder. The body is the error object. A chat owned by another founder is not distinguishable from a missing id.

### `DELETE /api/v1/ideas/{id}`

CSRF required. Signed-in founders only.

Deletes the signed-in founder's chat. A chat stored by another founder is not deleted.

`204` with an empty body.

`404` when the id is missing, or the chat belongs to another founder. The body is the error object. A chat owned by another founder is not distinguishable from a missing id.

### `GET /api/v1/model`

Signed-in founders only. No CSRF header.

Returns the model name used when a chat request omits `model`, and the allowlist the composer may pick from. This is not a page: `models` is that allowlist, not the collection envelope's `items`. A blank `AI_MODEL`, or an `AI_MODEL` outside the allowlist, returns `gpt-6.2-astra` and does not add the configured string to `models`. The response does not include `AI_API_KEY`. Census research and alignment do not use this allowlist. A blank `AI_MODEL` there still resolves to `gpt-5-mini`.

`200` body:

| Field | Type | Rule |
| --- | --- | --- |
| `model` | string | The id used when a request omits `model`. Blank `AI_MODEL`, or an `AI_MODEL` outside the allowlist, returns `gpt-6.2-astra`. An `AI_MODEL` in the allowlist returns that id |
| `models` | array of string | Closed chat catalog, in picker order: `gpt-6.2-astra`, `gpt-6.2-sol`, `gpt-6.1-sol`, `gpt-6.1-terra`, `gpt-6-astra`, `gpt-6-sol`, `gpt-6-luna`, `gpt-5.6-sol`. Always includes `model`. Not a page |

`401` when there is no session.

Research job object, returned by `GET /api/v1/research-jobs/{id}` and by an idempotent replay:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `directionId` | uuid | |
| `status` | enum | `PENDING`, `RUNNING`, `SUCCEEDED`, `FAILED`, or `CANCELLED` |
| `attemptCount` | integer | `0` or greater |
| `startedAt` | timestamp or null | Null until the job starts |
| `completedAt` | timestamp or null | Null until the job reaches a terminal status |
| `error` | string or null | Safe failure text. Null when there is no error. No provider payload and no key |
| `tokenUsage` | object or null | Null until known. Object fields: `promptTokens` (integer), `completionTokens` (integer), `totalTokens` (integer) |
| `estimatedCost` | number or null | Decimal cost in USD. Null until known |

Finding object:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `directionId` | uuid | |
| `researchSourceId` | uuid | The `research_source` retrieval row. Not the catalog id and not the job configuration |
| `originalReference` | string | Public locator stored on that retrieval |
| `retrievedAt` | timestamp | |
| `factualSummary` | string | Text. What that retrieval supports |
| `supportingEvidence` | string | Text. Passages from that retrieval |
| `aiInterpretation` | string | Text. Model interpretation. Not a verified fact |
| `unknowns` | string | Text. What the retrieval does not establish |
| `verificationStatus` | enum | `UNREVIEWED`, `CONFIRMED`, or `REJECTED` |

### `POST /api/v1/directions/{id}/research`

CSRF required.

Header:

| Header | Rule |
| --- | --- |
| `Idempotency-Key` | Required. A non-empty opaque string, at most 200 characters. Unique per direction: `(direction_id, idempotency_key)`. |

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `approvedResearchSourceId` | uuid | Required |

Outcomes, in this order:

| Outcome | Status | Body |
| --- | --- | --- |
| `Idempotency-Key` missing or blank | `400` | Error body. `fieldErrors` is `[{ "field": "Idempotency-Key", "message": "required" }]`. |
| Direction missing, or outside the caller's workspace | `404` | Error body |
| `approvedResearchSourceId` does not exist | `404` | Error body. The catalog is global. There is no per-workspace source list |
| The same key was already stored for this direction with the same body | `200` | The existing research job object. This is the original job, including its current `status`. Any workspace member retrying that key gets that job |
| The same key was already stored with a different body | `409` | Error body. `fieldErrors` is empty. |
| A different key, and a job for this direction is already `RUNNING` | `409` | Error body. `fieldErrors` is empty. |
| The founder exceeded the research rate or the research cost cap | `429` | Error body |
| A new job is created | `202` | `{ "jobId": "<uuid>", "status": "PENDING" }` |

`202` is used only when a new job is created. A repeated key with the same body is `200` even if that job is still `PENDING`. `Location` on `202` is `/api/v1/research-jobs/{jobId}`.

`PENDING` does not by itself produce `409`. The running-job conflict applies when the existing job's status is `RUNNING`. `SUCCEEDED`, `FAILED`, and `CANCELLED` do not block a new key.

The `202` body has exactly `jobId` and `status`. The `200` replay body is the full research job object, not the `202` shape.

### `GET /api/v1/research-jobs/{id}`

`200` with the research job object.

`404` when the job is missing or outside the caller's workspace.

The body does not include `source_config`, request headers sent to a provider, or raw API keys.

### `GET /api/v1/directions/{id}/findings`

Query: `limit`, `offset`, `sort`.

Allowed sort fields: `retrievedAt`, `verificationStatus`.

`200` page of finding objects for that direction.

`404` when the direction is missing or outside the caller's workspace.

## Phase 6 routes

These routes use the same authentication, CSRF, error body, and workspace visibility rules as the rest of this contract.

Opportunity object:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `title` | string | |
| `customerProblem` | string | |
| `targetCustomer` | string | |
| `businessType` | enum | `PHYSICAL_PRODUCT`, `SERVICE`, `SOFTWARE`, or `OTHER` |
| `findingIds` | uuid[] | Findings in the caller's workspace, in request order, duplicates rejected |
| `status` | enum | `DRAFT`, `UNDER_REVIEW`, `ADVANCED`, or `ARCHIVED` |
| `evaluationSummary` | string | Workspace prose. Not a founder decision |
| `version` | integer | Optimistic lock |
| `createdAt` | timestamp | |
| `updatedAt` | timestamp | |

Product object:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `opportunityId` | uuid | |
| `description` | string | |
| `targetBuyers` | string | |
| `differentiation` | string | |
| `estimatedCosts` | string | Notes, not verified cost |
| `feasibility` | string | Notes, not verified feasibility |
| `businessType` | enum | `PHYSICAL_PRODUCT`, `SERVICE`, `SOFTWARE`, or `OTHER`. Default `PHYSICAL_PRODUCT` |
| `createdAt` | timestamp | |
| `updatedAt` | timestamp | |

Decision object:

| Field | Type | Rule |
| --- | --- | --- |
| `id` | uuid | |
| `opportunityId` | uuid | |
| `decision` | enum | `ADVANCE`, `INVESTIGATE`, `REDESIGN`, or `ARCHIVE` |
| `rationale` | string | |
| `founderId` | uuid | The session founder who appended the row |
| `createdAt` | timestamp | |

Decisions are append-only. This contract has no update or delete for a decision.

### `GET /api/v1/opportunities`

Query: `status`, `limit`, `offset`, `sort`.

`status` is an optional exact match of `DRAFT`, `UNDER_REVIEW`, `ADVANCED`, or `ARCHIVED`.

Allowed sort fields: `createdAt`, `updatedAt`, `title`, `status`.

`200` page of opportunity objects in the caller's workspace.

### `POST /api/v1/opportunities`

CSRF required.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `title` | string | Required, non-blank |
| `customerProblem` | string | Required, non-blank |
| `targetCustomer` | string | Required, non-blank |
| `businessType` | enum | Optional. Defaults to `PHYSICAL_PRODUCT`. |
| `evaluationSummary` | string | Optional. Empty string when omitted. Not a founder decision |
| `findingIds` | uuid[] | Required. May be empty. Each id must be a finding in the caller's workspace. Duplicate ids are `400` on field `findingIds`. |

`201` with the opportunity object. `status` is `DRAFT`. `evaluationSummary` is an empty string when the client omits it. `version` is `1`. `Location` is `/api/v1/opportunities/{id}`.

`404` when any finding id is missing or outside the caller's workspace.

### `GET /api/v1/opportunities/{id}`

`200` with the opportunity object.

`404` when the id is missing or outside the caller's workspace.

### `GET /api/v1/opportunities/{id}/products`

Query: `limit`, `offset`, `sort`.

Allowed sort fields: `createdAt`.

`200` page of product objects.

`404` when the opportunity is missing or outside the caller's workspace.

### `POST /api/v1/opportunities/{id}/products`

CSRF required.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `description` | string | Required, non-blank |
| `targetBuyers` | string | Required, non-blank |
| `differentiation` | string | Required, non-blank |
| `estimatedCosts` | string | Required, non-blank. Notes, not a verified cost |
| `feasibility` | string | Required, non-blank. Notes, not verified feasibility |
| `businessType` | enum | Optional. Defaults to `PHYSICAL_PRODUCT` |

`201` with the product object. `Location` is `/api/v1/opportunities/{opportunityId}/products/{id}`. This contract does not define a separate GET-by-id for a product. The created product is read back through the products collection.

`404` when the opportunity is missing or outside the caller's workspace.

### `GET /api/v1/opportunities/{id}/decisions`

Query: `limit`, `offset`, `sort`.

Allowed sort fields: `createdAt`.

`200` page of decision objects. Default order is `createdAt,asc`.

`404` when the opportunity is missing or outside the caller's workspace.

### `POST /api/v1/opportunities/{id}/decisions`

CSRF required. Append-only.

Request body:

| Field | Type | Rule |
| --- | --- | --- |
| `decision` | enum | Required. `ADVANCE`, `INVESTIGATE`, `REDESIGN`, or `ARCHIVE`. |
| `rationale` | string | Required, non-blank |

`201` returns the new decision row. The body is the decision object. It is not an updated opportunity. `Location` is `/api/v1/opportunities/{opportunityId}/decisions/{decisionId}`. This contract does not define a separate GET-by-id for a decision. The row is read back through the decisions collection.

A decision does not change `opportunity.status`. Founders can disagree, so one founder's `ADVANCE` or `ARCHIVE` is not the workspace lifecycle. Status stays whatever it already was. This contract has no route that moves an opportunity between `DRAFT`, `UNDER_REVIEW`, `ADVANCED`, and `ARCHIVED`.

`404` when the opportunity is missing or outside the caller's workspace.

## Document boundary

This markdown is the contract. The Angular client in `frontend/src/app/core/api/generated/schema.ts` is generated from `/v3/api-docs`.

Implemented differences from the tables above:

- A new `@Version` row starts at `0`. Direction and opportunity responses return that stored value.
- `POST /api/v1/questionnaires` returns `id`, `founderId`, `templateId`, `status`, `answers`, and `submittedAt`. It does not yet return `templateVersion`, `createdAt`, or `updatedAt`.
- `POST /api/v1/directions` returns `id`, `title`, `status`, and `version`.
- `GET /api/v1/founders`, `GET /api/v1/alignments`, `GET /api/v1/directions`, and `PATCH /api/v1/directions/{id}` are not implemented.
- Collection `limit`, `offset`, and `sort` query parameters are not validated yet. The implemented collections return the matching rows for the caller's workspace.
- `tokenUsage` and `estimatedCost` stay null until a provider reports them. The fixture path does not invent token counts.
- `POST /e2e/login` exists only when `FOUNDERSLAB_E2E_LOGIN=true`. It is how Playwright signs in without the password form. It is absent when that flag is false.
- `AIProvider` throws when `AI_API_KEY` is unset. `FOUNDERSLAB_E2E_FIXTURES=true` supplies fixture Census and model adapters so tests and Playwright do not call live Census or a paid model. A set key and fixtures off uses the Spring AI 2.0.2 OpenAI adapter.
- `GET /api/v1/model` returns `model` and `models`. It does not return `AI_API_KEY`. Idea chat may send an allowlisted `model`. Census jobs and alignment stay on the process default.

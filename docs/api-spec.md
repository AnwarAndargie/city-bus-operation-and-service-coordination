# BusNexus API Specification (Ground Truth)

## 1. Conventions

- Base path: `/api/v1`
- Content type: `application/json`
- Time format: ISO-8601 UTC
- Auth: username/password login with token-based session (local)
- Trace header: `X-Trace-Id` request/response

### 1.1 Standard Response Envelope

```json
{
  "success": true,
  "message": "OK",
  "data": {},
  "timestamp": "2026-03-24T10:00:00Z",
  "traceId": "a9cc6e79-0e6e-4ffd-a4d6-76ea9d643f75"
}
```

### 1.2 Standard Pagination

```json
{
  "items": [],
  "page": 1,
  "size": 20,
  "total": 0,
  "totalPages": 0
}
```

Common query params:

- `page` (default 1)
- `size` (default 20, max 100)
- `sort` (e.g. `createdAt,desc`)

### 1.3 Error Envelope

```json
{
  "success": false,
  "message": "Validation failed",
  "errorCode": "VALIDATION_ERROR",
  "errors": [
    {
      "field": "password",
      "message": "must be at least 8 characters"
    }
  ],
  "timestamp": "2026-03-24T10:00:00Z",
  "traceId": "a9cc6e79-0e6e-4ffd-a4d6-76ea9d643f75"
}
```

## 2. Authentication APIs

### POST `/auth/login`

Role: public

Request:

```json
{
  "username": "dispatcher01",
  "password": "SecurePass123"
}
```

Rules:

- password must be >= 8 chars
- local verification only

Response data:

```json
{
  "token": "jwt-or-session-token",
  "expiresAt": "2026-03-24T18:00:00Z",
  "user": {
    "id": 1001,
    "username": "dispatcher01",
    "roles": ["DISPATCHER"]
  }
}
```

### POST `/auth/logout`

Role: authenticated

Response: success true

### GET `/auth/me`

Role: authenticated

Returns current profile and roles.

## 3. Passenger APIs

### GET `/passenger/search/suggestions`

Role: `PASSENGER`

Query:

- `q` required
- `limit` optional (default 10, max 20)

Behavior:

- supports pinyin/full initials/keywords
- returns autocomplete candidates

Response data:

```json
[
  {
    "type": "STOP",
    "id": 210,
    "display": "Central Park Stop",
    "matchedBy": "PINYIN_INITIAL"
  }
]
```

### GET `/passenger/search`

Role: `PASSENGER`

Query:

- `q` required
- `page`, `size`

Behavior:

- route number/stop name/keyword search
- pinyin and initial-letter matching
- deduplication before pagination
- ranking by frequency priority + stop popularity

Response data:

```json
{
  "items": [
    {
      "stopId": 210,
      "stopName": "Central Park Stop",
      "routeNumbers": ["12", "23"],
      "frequencyScore": 0.91,
      "popularityScore": 0.87,
      "finalScore": 0.894
    }
  ],
  "page": 1,
  "size": 20,
  "total": 1,
  "totalPages": 1
}
```

### GET `/passenger/preferences/notifications`

Role: `PASSENGER`

Returns reminder toggle + DND period + lead minutes.

### PUT `/passenger/preferences/notifications`

Role: `PASSENGER`

Request:

```json
{
  "enabled": true,
  "dndEnabled": true,
  "dndStart": "22:00",
  "dndEnd": "07:00",
  "remindBeforeMinutes": 10,
  "missedCheckinAfterMinutes": 5
}
```

Validation:

- reminder minutes > 0
- missed check-in minutes > 0

### GET `/passenger/messages`

Role: `PASSENGER`

Query:

- `status` optional (`UNREAD|READ|ARCHIVED`)
- pagination params

Returns paginated message center entries.

### PATCH `/passenger/messages/{messageId}/read`

Role: `PASSENGER`

Marks one message as read.

## 4. Dispatcher APIs

### GET `/dispatcher/tasks`

Role: `DISPATCHER`

Query:

- `category` optional
- `status` optional
- pagination params

Returns task dashboard data.

### GET `/dispatcher/tasks/{taskId}`

Role: `DISPATCHER`

Returns full task payload, process state, assignees, history.

### POST `/dispatcher/tasks/{taskId}/approve`

Role: `DISPATCHER`

Request:

```json
{
  "comment": "Reviewed and approved",
  "decision": "APPROVE"
}
```

### POST `/dispatcher/tasks/{taskId}/reject`

Role: `DISPATCHER`

Request contains rejection reason.

### POST `/dispatcher/tasks/{taskId}/return`

Role: `DISPATCHER`

Returns task for resubmission with required changes.

### POST `/dispatcher/tasks/batch`

Role: `DISPATCHER`

Request:

```json
{
  "taskIds": [101, 102, 103],
  "action": "APPROVE",
  "comment": "Batch approved"
}
```

## 5. Administrator APIs

### Notification Templates

- GET `/admin/templates`
- POST `/admin/templates`
- PUT `/admin/templates/{templateId}`
- DELETE `/admin/templates/{templateId}`

Template fields include `code`, `title`, `body`, `sensitivityLevel`, `enabled`.

### Sorting Rule Weights

- GET `/admin/sorting-weights`
- PUT `/admin/sorting-weights`

Request example:

```json
{
  "frequencyPriorityWeight": 0.6,
  "stopPopularityWeight": 0.4,
  "versionComment": "Default production baseline"
}
```

### Field Standard Dictionaries

- GET `/admin/dictionaries`
- POST `/admin/dictionaries`
- PUT `/admin/dictionaries/{dictionaryId}`
- DELETE `/admin/dictionaries/{dictionaryId}`

## 6. Data Integration APIs

### POST `/admin/integration/import`

Role: `ADMIN`

Triggers parsing/cleaning pipeline for HTML or JSON payload references.

### GET `/admin/integration/jobs`

Role: `ADMIN|DISPATCHER`

Paginated ingestion job list with status and error summary.

### GET `/admin/integration/jobs/{jobId}`

Role: `ADMIN|DISPATCHER`

Returns parsing, mapping, cleaning, and persistence audit details.

## 7. Workflow APIs

### POST `/dispatcher/workflows/instances`

Creates process instance from category-specific definition.

### GET `/dispatcher/workflows/instances/{instanceId}`

Returns process graph progress and active nodes.

### GET `/dispatcher/workflows/instances/{instanceId}/history`

Returns ordered transitions including joint/parallel branch outcomes.

## 8. Observability APIs

### GET `/system/health`

Alias to Actuator health for local operations.

### GET `/system/diagnostics`

Role: `ADMIN`

Returns current queue backlog, API latency summary, alert triggers.

### GET `/system/alerts`

Role: `ADMIN`

Paginated local alerts (queue threshold, P95 > 500ms).

## 9. Event and Queue Contracts

Internal exchanges/queues (names are fixed contracts):

- exchange: `busnexus.events`
- queue: `busnexus.notifications`
- queue: `busnexus.workflow`
- queue: `busnexus.escalation`

Event envelope:

```json
{
  "eventId": "uuid",
  "eventType": "REMINDER_DUE",
  "occurredAt": "2026-03-24T10:00:00Z",
  "traceId": "uuid",
  "payload": {}
}
```

## 10. Security and Desensitization Rules

- message content desensitized by `sensitivityLevel`
- high sensitivity masks personal or location details
- authorization failures return `403`
- unauthenticated access returns `401`

## 11. Status and Error Codes

Recommended error codes:

- `VALIDATION_ERROR`
- `AUTH_FAILED`
- `FORBIDDEN`
- `NOT_FOUND`
- `WORKFLOW_TRANSITION_INVALID`
- `INTEGRATION_PARSE_ERROR`
- `QUEUE_PUBLISH_ERROR`
- `INTERNAL_ERROR`

HTTP mapping:

- 200/201 success
- 400 validation
- 401 unauthenticated
- 403 unauthorized
- 404 not found
- 409 conflict/state violation
- 422 business rule failure
- 500 internal server error

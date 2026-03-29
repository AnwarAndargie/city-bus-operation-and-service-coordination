# BusNexus System Design (Ground Truth)

## 1. Product Scope

BusNexus is a city bus operation and service coordination platform for three roles:

- **Passenger**: route/stop search, reminder preferences, message center
- **Dispatcher**: workflow task handling and approvals
- **Operation Administrator**: templates, sorting weights, standard dictionaries

This document is the implementation baseline for upcoming development.

## 1.1 Final Resolved Business Decisions (10)

1. Passenger access is search-first and search-only for route/stop discovery; no passenger-facing route management surface exists.
2. Search ranking is fixed to `finalScore = (frequencyPriority x frequencyPriorityWeight) + (stopPopularity x stopPopularityWeight)` with admin-maintained weight versions.
3. Duplicate stop candidates are removed by canonical stop identity before pagination to keep result pages stable and deterministic.
4. Passenger journey is fixed to `Search -> Optional Reserve/Check-in -> Notification Preferences -> Message Center`.
5. Reminder delivery is in-platform only; default lead time is 10 minutes before scheduled start and missed check-in notice is triggered 5 minutes after scheduled start.
6. DND is enabled by default (`22:00` to `07:00`) and enforced by the internal scheduled consumer when writing messages.
7. Dispatcher work items are system-created only and follow the state machine `PENDING -> UNDER_REVIEW -> APPROVED|REJECTED|RETURNED`.
8. Any pending or under-review dispatcher task older than 24 hours triggers escalation and local alert creation.
9. Admin configuration changes (templates, sorting weights, dictionaries, integration impacts) always require dispatcher approval through generated workflow tasks.
10. Data import pipeline supports HTML and JSON sources with configurable mapping, cleaning, versioning, and full auditability; no external channels, payment, or live-tracking scope is included.

## 2. Technical Baseline

- Frontend: Angular (standalone components)
- Backend: Spring Boot 3.x, Java 21, Maven
- Database: PostgreSQL 16 (single source of truth for all business data)
- Queue: RabbitMQ 3.13 (internal notifications and workflow events only)
- Deployment: Offline LAN, Docker Compose one-command startup
- External channels: not used (no SMS/email/push dependencies)

## 3. High-Level Architecture

### 3.1 Runtime Components

- `frontend` (Angular SPA container)
- `backend` (REST APIs + scheduler + workflow engine)
- `postgres` (business data + audit + config + message records)
- `rabbitmq` (message fan-out and async orchestration)

### 3.2 Layering Rules (Backend)

- Controller: API contract, DTO validation, role checks
- Service: business logic, orchestration, transaction boundaries
- Repository: JPA persistence and query implementations
- Domain model: entities/value objects/enums
- Infra: MQ producers/consumers, scheduler, parser adapters, observability

No database calls in controllers. No transport DTO leakage into repositories.

### 3.3 Frontend Structure

Use semantic folders and feature boundaries:

- `frontend/src/app/features/passenger`
- `frontend/src/app/features/dispatcher`
- `frontend/src/app/features/admin`
- `frontend/src/app/core` (auth, guards, global interceptors, app shell)
- `frontend/src/app/shared` (reusable components)
- `frontend/src/app/api` (typed API clients)
- `frontend/src/app/utils` (pure helpers)

## 4. Core Business Capabilities

### 4.1 Passenger Search

Search entry supports:

- route number
- stop name
- keyword
- pinyin and initial-letter matching
- autocomplete suggestions

Search ranking formula:

`final_score = (frequency_priority_weight * frequency_score) + (stop_popularity_weight * popularity_score)`

System behaviors:

- deduplicate by canonical stop identity before pagination
- return clean paginated response objects
- traceable query execution with `traceId`

### 4.2 Reminder Preferences and Message Center

- per passenger reminder toggle
- DND period (`22:00` to `07:00` default configurable)
- default reminder lead time: 10 minutes before arrival/checkpoint
- missed check-in notice: 5 minutes after start time
- centralized message center with status (`UNREAD`, `READ`, `ARCHIVED`)
- sensitivity-aware desensitization at render time

### 4.3 Dispatcher Workflow Engine

Task categories:

- route data change approval
- reminder rule configuration approval
- abnormal data review

Workflow requirements:

- conditional branching
- joint/parallel approvals
- return for resubmission
- timeout escalation (unprocessed for 24h)
- visual progress tracking
- batch processing

Execution model:

- process instances and task instances persisted in PostgreSQL
- transitions emitted to RabbitMQ
- timeout scanner publishes escalation events

### 4.4 Administrator Configuration

Administrators can maintain:

- notification templates
- sorting rule weights
- field standard dictionaries
- cleaning rule definitions

All changes are versioned and audited.

## 5. Data Integration and Cleaning Pipeline

### 5.1 Source Parsing

Supported source structures:

- HTML templates
- JSON templates

Processing stages:

1. ingest raw payload with source metadata
2. parse into normalized intermediate model
3. map source fields using configurable mapping rules
4. apply cleaning rules
5. validate and persist into domain tables
6. store ingestion and cleaning audit logs

### 5.2 Standardization Rules

- stop name/address/residential name normalized by dictionary and trim rules
- apartment type normalized to configured enum dictionary
- area normalized to `㎡`
- price normalized to `yuan/month`
- missing values persisted as `NULL`
- each null-fill records source and cleaning rule ID

### 5.3 Version Management

- maintain structure version for stop schema evolution
- any field mapping change increments mapping version
- queries can inspect active and historical versions

## 6. Security and Authentication

- local username/password login only
- minimum password length: 8
- salted password hashing
- role-based endpoint authorization (`PASSENGER`, `DISPATCHER`, `ADMIN`)
- no external identity provider in current scope

## 7. Notification and Queue Model

All notifications go through internal queue flow:

1. business event generated
2. event persisted (outbox pattern)
3. message published to RabbitMQ
4. local consumers process and write in-platform messages
5. scheduler enforces delayed checks/reminders/escalations

No external delivery channels are integrated.

## 8. Observability and Diagnostics

### 8.1 Logging and Tracing

- structured logs with `traceId`
- trace propagation via `X-Trace-Id`
- key paths traced: search, parsing, workflow transitions, queue consumption

### 8.2 Metrics and Health

- API latency metrics (including P95)
- queue backlog depth metrics
- workflow timeout count metrics
- parser success/failure counters
- health checks for database and queue

### 8.3 Local Alert Rules

Trigger local alert + diagnostic report when:

- queue backlog exceeds threshold
- API P95 response time exceeds 500ms

Diagnostic report includes trace samples, slow endpoints, consumer lag, and suggested checks.

## 9. Data Model Blueprint (Implementation Targets)

The executable database ground truth is defined in `docs/database-schema.md` and implemented through Flyway migrations in `fullstack/backend/src/main/resources/db/migration/`.

Planned primary tables:

- `users`, `roles`, `user_roles`
- `routes`, `stops`, `route_stops`
- `search_logs`, `stop_popularity_stats`
- `passenger_preferences`, `dnd_windows`
- `messages`, `message_templates`, `message_delivery_logs`
- `workflow_definitions`, `workflow_instances`, `workflow_tasks`, `workflow_transitions`
- `sorting_rule_weights`, `field_dictionaries`, `cleaning_rules`
- `raw_ingestion_records`, `field_mapping_versions`, `cleaning_audit_logs`
- `system_alerts`, `metric_snapshots`

## 10. Non-Functional Targets

- clean API response envelopes
- paginated list endpoints by default
- deterministic sorting and deduplication
- idempotent queue consumers where applicable
- configuration-driven business rules

## 11. Delivery Constraints

- one-command startup: `docker compose up -d --build`
- all runtime dependencies are local containers
- no private intranet references in configs
- no secrets stored in repository

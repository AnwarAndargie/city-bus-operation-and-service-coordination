# BusNexus Final PostgreSQL Schema

## Overview

- Database engine: PostgreSQL 16+
- Logical schema: `busnexus`
- Migration source of truth: `fullstack/backend/src/main/resources/db/migration/`
- Final state is the result of applying `V1__init_schema.sql`, `V2__seed_data.sql`, `V3__workflow_reservations_notifications.sql`, and `V4__integration_observability_hardening.sql`

## Design Notes

- Passenger route and stop visibility is search-only; there are no passenger route management tables beyond imported `routes`, `stops`, and `route_stops`.
- Reservations are created from passenger search results and drive reminder and missed check-in notifications.
- Dispatcher work is system-created only and follows a simple workflow state machine: `PENDING -> UNDER_REVIEW -> APPROVED|REJECTED|RETURNED`.
- Notifications are in-platform only. RabbitMQ is the delivery mechanism, while `messages` stores the delivered message center records.
- No live tracking tables and no payment tables exist in the final schema.

## Identity and Access

### `users` (`User`)

Purpose: local application users authenticated on the offline LAN.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `username` | `VARCHAR(100)` | no |  | unique login name |
| `password_hash` | `VARCHAR(255)` | no |  | BCrypt password hash |
| `enabled` | `BOOLEAN` | no | `TRUE` | active/inactive flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last update timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (username)`

Indexes:
- unique index from `UNIQUE (username)`

### `roles` (`Role`)

Purpose: authorization roles.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `code` | `VARCHAR(50)` | no |  | unique role code: `PASSENGER`, `DISPATCHER`, `ADMIN` |
| `name` | `VARCHAR(100)` | no |  | display name |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (code)`

### `user_roles`

Purpose: many-to-many user/role assignment.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `user_id` | `BIGINT` | no |  | FK -> `users.id` |
| `role_id` | `BIGINT` | no |  | FK -> `roles.id` |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (user_id, role_id)`
- `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE`

### `user_sessions`

Purpose: token-based local sessions.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `user_id` | `BIGINT` | no |  | FK -> `users.id` |
| `token` | `VARCHAR(128)` | no |  | unique session token |
| `expires_at` | `TIMESTAMPTZ` | no |  | expiration timestamp |
| `revoked` | `BOOLEAN` | no | `FALSE` | revocation flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (token)`
- `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`

Indexes:
- `idx_user_sessions_user_revoked (user_id, revoked)`

## Transit Search Domain

### `routes` (`Route`)

Purpose: imported route master data.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `route_number` | `VARCHAR(50)` | no |  | unique public route number |
| `route_name` | `VARCHAR(255)` | no |  | route display name |
| `enabled` | `BOOLEAN` | no | `TRUE` | active flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | import timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (route_number)`

### `stops` (`Stop`)

Purpose: imported stop master data plus search metadata.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `stop_name` | `VARCHAR(255)` | no |  | stop display name |
| `stop_name_pinyin` | `VARCHAR(255)` | yes |  | pinyin search aid |
| `address` | `VARCHAR(255)` | yes |  | normalized address |
| `residential_area_name` | `VARCHAR(255)` | yes |  | housing-area metadata |
| `apartment_type` | `VARCHAR(100)` | yes |  | normalized apartment type |
| `area_m2` | `NUMERIC(10,2)` | yes |  | housing area in square meters |
| `price_yuan_month` | `NUMERIC(12,2)` | yes |  | normalized monthly rent |
| `popularity_score` | `NUMERIC(8,4)` | no | `0` | search ranking popularity factor |
| `enabled` | `BOOLEAN` | no | `TRUE` | active flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | import timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `CHECK (popularity_score >= 0)`

Indexes:
- `idx_stops_name (stop_name)`
- `idx_stops_name_pinyin (stop_name_pinyin)`

### `route_stops`

Purpose: ordered route-to-stop mapping.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `route_id` | `BIGINT` | no |  | FK -> `routes.id` |
| `stop_id` | `BIGINT` | no |  | FK -> `stops.id` |
| `sequence_no` | `INT` | no |  | positive stop order within the route |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (route_id, stop_id)`
- `FOREIGN KEY (route_id) REFERENCES routes(id) ON DELETE CASCADE`
- `FOREIGN KEY (stop_id) REFERENCES stops(id) ON DELETE CASCADE`
- `CHECK (sequence_no > 0)`

Indexes:
- `idx_route_stops_stop_id (stop_id)`

### `reservations` (`Reservation`)

Purpose: passenger reserve/check-in records created from search results.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `user_id` | `BIGINT` | no |  | FK -> `users.id` |
| `stop_id` | `BIGINT` | no |  | FK -> `stops.id` |
| `route_id` | `BIGINT` | yes |  | FK -> `routes.id` |
| `scheduled_start_time` | `TIMESTAMPTZ` | no |  | service start used for reminders and missed check-in logic |
| `status` | `VARCHAR(30)` | no |  | `RESERVED` or `MISSED` |
| `reminder_queued_at` | `TIMESTAMPTZ` | yes |  | first time reminder event was queued |
| `missed_checkin_notified` | `BOOLEAN` | no | `FALSE` | duplicate-prevention flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | reservation created timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last update timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `FOREIGN KEY (stop_id) REFERENCES stops(id) ON DELETE CASCADE`
- `FOREIGN KEY (route_id) REFERENCES routes(id) ON DELETE SET NULL`
- `CHECK (status IN ('RESERVED', 'MISSED'))`

Indexes:
- `idx_reservations_user_created (user_id, created_at DESC)`
- `idx_reservations_status_schedule (status, scheduled_start_time)`

## Passenger Preferences and Messaging

### `notification_preferences` (`NotificationPreference`)

Purpose: passenger message settings used by the scheduled queue consumer.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `user_id` | `BIGINT` | no |  | unique FK -> `users.id` |
| `enabled` | `BOOLEAN` | no | `TRUE` | master on/off switch |
| `dnd_enabled` | `BOOLEAN` | no | `TRUE` | DND switch |
| `dnd_start` | `TIME` | no | `'22:00:00'` | DND window start |
| `dnd_end` | `TIME` | no | `'07:00:00'` | DND window end |
| `remind_before_minutes` | `INT` | no | `10` | reminder lead time |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last update timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (user_id)`
- `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `CHECK (remind_before_minutes > 0)`

### `messages` (`Message`)

Purpose: in-platform message center records created after queue consumption.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `user_id` | `BIGINT` | no |  | FK -> `users.id` |
| `title` | `VARCHAR(255)` | no |  | rendered title |
| `content` | `TEXT` | no |  | rendered body |
| `sensitivity_level` | `VARCHAR(20)` | no | `'LOW'` | `LOW`, `MEDIUM`, `HIGH` |
| `status` | `VARCHAR(20)` | no | `'UNREAD'` | `UNREAD`, `READ`, `ARCHIVED` |
| `event_type` | `VARCHAR(100)` | no |  | originating event type |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | delivery timestamp |
| `read_at` | `TIMESTAMPTZ` | yes |  | read timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `CHECK (sensitivity_level IN ('LOW', 'MEDIUM', 'HIGH'))`
- `CHECK (status IN ('UNREAD', 'READ', 'ARCHIVED'))`

Indexes:
- `idx_messages_user_status_created (user_id, status, created_at DESC)`

### `message_templates`

Purpose: admin-managed in-platform templates.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `code` | `VARCHAR(100)` | no |  | unique template code |
| `title` | `VARCHAR(255)` | no |  | template title |
| `body` | `TEXT` | no |  | template body |
| `sensitivity_level` | `VARCHAR(20)` | no |  | `LOW`, `MEDIUM`, `HIGH` |
| `enabled` | `BOOLEAN` | no | `TRUE` | active flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last update timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (code)`
- `CHECK (sensitivity_level IN ('LOW', 'MEDIUM', 'HIGH'))`

## Dispatcher Workflow and Tasking

### `tasks` (`Task`)

Purpose: system-created dispatcher review tasks for import changes, abnormal cleaning results, and admin configuration changes.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `category` | `VARCHAR(100)` | no |  | task category such as `DATA_IMPORT_CHANGE` |
| `status` | `VARCHAR(50)` | no |  | `PENDING`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `RETURNED` |
| `title` | `VARCHAR(255)` | no |  | short task summary |
| `payload_json` | `JSONB` | no | `'{}'::jsonb` | structured task payload |
| `assigned_to` | `BIGINT` | yes |  | FK -> `users.id`, optional dispatcher assignment |
| `submitted_by` | `BIGINT` | yes |  | FK -> `users.id`, nullable for system-generated tasks |
| `submitted_at` | `TIMESTAMPTZ` | no | `NOW()` | submission timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last state update timestamp |
| `deadline_at` | `TIMESTAMPTZ` | no |  | 24-hour escalation deadline |
| `escalation_alert_sent` | `BOOLEAN` | no | `FALSE` | duplicate escalation guard |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (assigned_to) REFERENCES users(id) ON DELETE SET NULL`
- `FOREIGN KEY (submitted_by) REFERENCES users(id) ON DELETE SET NULL`
- `CHECK (status IN ('PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'RETURNED'))`

Indexes:
- `idx_tasks_category_status (category, status)`
- `idx_tasks_deadline (deadline_at)`

### `workflow_instances` (`WorkflowInstance`)

Purpose: one workflow instance per dispatcher task.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `task_id` | `BIGINT` | no |  | unique FK -> `tasks.id` |
| `definition_code` | `VARCHAR(100)` | no |  | workflow/category code |
| `status` | `VARCHAR(50)` | no |  | mirrors task state machine |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last transition timestamp |
| `deadline_at` | `TIMESTAMPTZ` | no |  | copied from `tasks.deadline_at` |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (task_id)`
- `FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE`
- `CHECK (status IN ('PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'RETURNED'))`

### `workflow_transitions`

Purpose: ordered history of workflow state changes.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `workflow_instance_id` | `BIGINT` | no |  | FK -> `workflow_instances.id` |
| `from_state` | `VARCHAR(50)` | no |  | previous state |
| `to_state` | `VARCHAR(50)` | no |  | new state |
| `action` | `VARCHAR(50)` | no |  | transition action |
| `actor_user_id` | `BIGINT` | yes |  | FK -> `users.id`, nullable for system actions |
| `comment` | `TEXT` | yes |  | dispatcher or system note |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | transition timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (workflow_instance_id) REFERENCES workflow_instances(id) ON DELETE CASCADE`
- `FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL`

Indexes:
- `idx_workflow_transitions_instance_created (workflow_instance_id, created_at)`

## Administration, Governance, and Integration

### `sorting_rule_weights` (`SortingWeight`)

Purpose: search ranking weights managed by Admin.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `frequency_priority_weight` | `NUMERIC(8,4)` | no |  | multiplier for route frequency priority |
| `stop_popularity_weight` | `NUMERIC(8,4)` | no |  | multiplier for stop popularity |
| `version_comment` | `VARCHAR(255)` | yes |  | change note |
| `active` | `BOOLEAN` | no | `TRUE` | active row flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `CHECK (frequency_priority_weight >= 0)`
- `CHECK (stop_popularity_weight >= 0)`

Indexes:
- `idx_sorting_rule_weights_active_created (active, created_at DESC)`

### `field_dictionaries` (`DictionaryEntry`)

Purpose: admin-managed dictionary entries used during import normalization.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `dictionary_type` | `VARCHAR(100)` | no |  | entry group |
| `dictionary_key` | `VARCHAR(100)` | no |  | unique key inside the group |
| `dictionary_value` | `VARCHAR(255)` | no |  | normalized display or canonical value |
| `enabled` | `BOOLEAN` | no | `TRUE` | active flag |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (dictionary_type, dictionary_key)`

### `cleaning_rules` (`CleaningRule`)

Purpose: rules applied by the import cleaning pipeline.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `rule_code` | `VARCHAR(100)` | no |  | unique rule code |
| `field_name` | `VARCHAR(100)` | no |  | target field |
| `rule_expression` | `TEXT` | no |  | rule logic or function name |
| `enabled` | `BOOLEAN` | no | `TRUE` | active flag |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `UNIQUE (rule_code)`

### `integration_jobs` (`IntegrationJob`)

Purpose: admin-triggered import executions and their pipeline summaries.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `source_type` | `VARCHAR(20)` | no |  | `HTML` or `JSON` |
| `status` | `VARCHAR(50)` | no |  | `PENDING`, `PARSING`, `SUCCESS`, `FAILED` |
| `request_payload_json` | `JSONB` | no | `'{}'::jsonb` | input payload or reference |
| `result_payload_json` | `JSONB` | no | `'{}'::jsonb` | parsed/cleaned result summary |
| `error_message` | `TEXT` | yes |  | failure summary |
| `created_by` | `BIGINT` | yes |  | FK -> `users.id` |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | job creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | no | `NOW()` | last update timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL`
- `CHECK (source_type IN ('HTML', 'JSON'))`
- `CHECK (status IN ('PENDING', 'PARSING', 'SUCCESS', 'FAILED'))`

Indexes:
- `idx_integration_jobs_status_created (status, created_at DESC)`

### `field_mapping_versions`

Purpose: versioned source-to-canonical field mapping snapshots per integration source type.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `integration_job_id` | `BIGINT` | no |  | FK -> `integration_jobs.id` |
| `source_type` | `VARCHAR(20)` | no |  | `HTML` or `JSON` |
| `version_no` | `INT` | no |  | monotonically increasing by source type |
| `mapping_json` | `JSONB` | no | `'{}'::jsonb` | mapping contract document |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | creation timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (integration_job_id) REFERENCES integration_jobs(id) ON DELETE CASCADE`
- `UNIQUE (source_type, version_no)`

### `cleaning_audit_logs`

Purpose: per-field normalization audit records written during integration cleaning.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `integration_job_id` | `BIGINT` | no |  | FK -> `integration_jobs.id` |
| `field_name` | `VARCHAR(100)` | no |  | normalized field name |
| `raw_value` | `TEXT` | yes |  | original source value |
| `normalized_value` | `TEXT` | yes |  | cleaned value |
| `source_status` | `VARCHAR(30)` | no |  | `ORIGINAL`, `NORMALIZED`, `NULL_FILLED`, `INVALID` |
| `rule_code` | `VARCHAR(100)` | yes |  | rule used for normalization |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | audit timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (integration_job_id) REFERENCES integration_jobs(id) ON DELETE CASCADE`
- `CHECK (source_status IN ('ORIGINAL', 'NORMALIZED', 'NULL_FILLED', 'INVALID'))`

### `audit_logs` (`AuditLog`)

Purpose: workflow, queue, and system audit trail.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `event_type` | `VARCHAR(100)` | no |  | audit event name |
| `entity_type` | `VARCHAR(100)` | no |  | entity or channel type |
| `entity_id` | `VARCHAR(100)` | no |  | referenced business or event id |
| `actor_user_id` | `BIGINT` | yes |  | FK -> `users.id` |
| `trace_id` | `VARCHAR(100)` | yes |  | request trace id |
| `details_json` | `JSONB` | no | `'{}'::jsonb` | structured details |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | audit timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL`

Indexes:
- `idx_audit_logs_event_created (event_type, created_at DESC)`
- `idx_audit_logs_trace (trace_id)`

## Observability

### `system_alerts`

Purpose: operational alerts including workflow timeout escalations.

| Column | Type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `BIGSERIAL` | no |  | primary key |
| `alert_type` | `VARCHAR(100)` | no |  | alert category |
| `severity` | `VARCHAR(20)` | no |  | `LOW`, `MEDIUM`, `HIGH` |
| `status` | `VARCHAR(20)` | no | `'OPEN'` | `OPEN` or `RESOLVED` |
| `message` | `TEXT` | no |  | alert text |
| `details_json` | `JSONB` | no | `'{}'::jsonb` | structured context |
| `created_at` | `TIMESTAMPTZ` | no | `NOW()` | alert creation timestamp |
| `resolved_at` | `TIMESTAMPTZ` | yes |  | resolution timestamp |

Constraints:
- `PRIMARY KEY (id)`
- `CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH'))`
- `CHECK (status IN ('OPEN', 'RESOLVED'))`

Indexes:
- `idx_system_alerts_status_created (status, created_at DESC)`

## Relationship Summary

- `users` 1-N `user_sessions`
- `users` N-M `roles` through `user_roles`
- `users` 1-1 `notification_preferences`
- `users` 1-N `messages`
- `users` 1-N `reservations`
- `routes` N-M `stops` through `route_stops`
- `routes` 1-N `reservations`
- `stops` 1-N `reservations`
- `tasks` 1-1 `workflow_instances`
- `workflow_instances` 1-N `workflow_transitions`
- `integration_jobs` 1-N `field_mapping_versions`
- `integration_jobs` 1-N `cleaning_audit_logs`
- `users` optionally reference `tasks.assigned_to`, `tasks.submitted_by`, `workflow_transitions.actor_user_id`, `integration_jobs.created_by`, and `audit_logs.actor_user_id`

## Status and Enum-Like Constraint Summary

- `messages.sensitivity_level`: `LOW`, `MEDIUM`, `HIGH`
- `messages.status`: `UNREAD`, `READ`, `ARCHIVED`
- `reservations.status`: `RESERVED`, `MISSED`
- `tasks.status`: `PENDING`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `RETURNED`
- `workflow_instances.status`: `PENDING`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `RETURNED`
- `integration_jobs.source_type`: `HTML`, `JSON`
- `integration_jobs.status`: `PENDING`, `PARSING`, `SUCCESS`, `FAILED`
- `system_alerts.severity`: `LOW`, `MEDIUM`, `HIGH`
- `system_alerts.status`: `OPEN`, `RESOLVED`

## Seeded Reference Data

- Roles: `PASSENGER`, `DISPATCHER`, `ADMIN`
- Search weighting baseline: `0.6000 / 0.4000`
- Message templates: `RESERVATION_SUCCESS`, `REMINDER_UPCOMING`, `MISSED_CHECKIN`, `WORKFLOW_ESCALATION`, `ADMIN_CHANGE_PENDING_APPROVAL`
- Local seed users: `passenger01`, `passenger02`, `dispatcher01`, `admin01`, `disabled01`

CREATE SCHEMA IF NOT EXISTS busnexus;

CREATE TABLE IF NOT EXISTS busnexus.users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_users_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS busnexus.roles (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uq_roles_code UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS busnexus.user_roles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES busnexus.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES busnexus.roles(id) ON DELETE CASCADE,
    CONSTRAINT uq_user_roles_user_role UNIQUE (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS busnexus.user_sessions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token VARCHAR(128) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES busnexus.users(id) ON DELETE CASCADE,
    CONSTRAINT uq_user_sessions_token UNIQUE (token)
);
CREATE INDEX IF NOT EXISTS idx_user_sessions_user_revoked ON busnexus.user_sessions(user_id, revoked);

CREATE TABLE IF NOT EXISTS busnexus.routes (
    id BIGSERIAL PRIMARY KEY,
    route_number VARCHAR(50) NOT NULL,
    route_name VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_routes_route_number UNIQUE (route_number)
);

CREATE TABLE IF NOT EXISTS busnexus.stops (
    id BIGSERIAL PRIMARY KEY,
    stop_name VARCHAR(255) NOT NULL,
    stop_name_pinyin VARCHAR(255),
    address VARCHAR(255),
    residential_area_name VARCHAR(255),
    apartment_type VARCHAR(100),
    area_m2 NUMERIC(10,2),
    price_yuan_month NUMERIC(12,2),
    popularity_score NUMERIC(8,4) NOT NULL DEFAULT 0,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_stops_popularity_score CHECK (popularity_score >= 0)
);
CREATE INDEX IF NOT EXISTS idx_stops_name ON busnexus.stops(stop_name);
CREATE INDEX IF NOT EXISTS idx_stops_name_pinyin ON busnexus.stops(stop_name_pinyin);

CREATE TABLE IF NOT EXISTS busnexus.route_stops (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL,
    stop_id BIGINT NOT NULL,
    sequence_no INT NOT NULL,
    CONSTRAINT fk_route_stops_route FOREIGN KEY (route_id) REFERENCES busnexus.routes(id) ON DELETE CASCADE,
    CONSTRAINT fk_route_stops_stop FOREIGN KEY (stop_id) REFERENCES busnexus.stops(id) ON DELETE CASCADE,
    CONSTRAINT uq_route_stops_route_stop UNIQUE (route_id, stop_id),
    CONSTRAINT ck_route_stops_sequence_no CHECK (sequence_no > 0)
);
CREATE INDEX IF NOT EXISTS idx_route_stops_stop_id ON busnexus.route_stops(stop_id);

CREATE TABLE IF NOT EXISTS busnexus.notification_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    dnd_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    dnd_start TIME NOT NULL DEFAULT '22:00:00',
    dnd_end TIME NOT NULL DEFAULT '07:00:00',
    remind_before_minutes INT NOT NULL DEFAULT 10,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_notification_preferences_user FOREIGN KEY (user_id) REFERENCES busnexus.users(id) ON DELETE CASCADE,
    CONSTRAINT uq_notification_preferences_user UNIQUE (user_id),
    CONSTRAINT ck_notification_preferences_remind_before CHECK (remind_before_minutes > 0)
);

CREATE TABLE IF NOT EXISTS busnexus.messages (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    sensitivity_level VARCHAR(20) NOT NULL DEFAULT 'LOW',
    status VARCHAR(20) NOT NULL DEFAULT 'UNREAD',
    event_type VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    read_at TIMESTAMPTZ,
    CONSTRAINT fk_messages_user FOREIGN KEY (user_id) REFERENCES busnexus.users(id) ON DELETE CASCADE,
    CONSTRAINT ck_messages_sensitivity_level CHECK (sensitivity_level IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_messages_status CHECK (status IN ('UNREAD', 'READ', 'ARCHIVED'))
);
CREATE INDEX IF NOT EXISTS idx_messages_user_status_created ON busnexus.messages(user_id, status, created_at DESC);

CREATE TABLE IF NOT EXISTS busnexus.message_templates (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(100) NOT NULL,
    title VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,
    sensitivity_level VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_message_templates_code UNIQUE (code),
    CONSTRAINT ck_message_templates_sensitivity_level CHECK (sensitivity_level IN ('LOW', 'MEDIUM', 'HIGH'))
);

CREATE TABLE IF NOT EXISTS busnexus.tasks (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    assigned_to BIGINT,
    submitted_by BIGINT,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deadline_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_tasks_assigned_to FOREIGN KEY (assigned_to) REFERENCES busnexus.users(id) ON DELETE SET NULL,
    CONSTRAINT fk_tasks_submitted_by FOREIGN KEY (submitted_by) REFERENCES busnexus.users(id) ON DELETE SET NULL,
    CONSTRAINT ck_tasks_status CHECK (status IN ('PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'RETURNED'))
);
CREATE INDEX IF NOT EXISTS idx_tasks_category_status ON busnexus.tasks(category, status);
CREATE INDEX IF NOT EXISTS idx_tasks_deadline ON busnexus.tasks(deadline_at);

CREATE TABLE IF NOT EXISTS busnexus.workflow_instances (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    definition_code VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_workflow_instances_task FOREIGN KEY (task_id) REFERENCES busnexus.tasks(id) ON DELETE CASCADE,
    CONSTRAINT uq_workflow_instances_task UNIQUE (task_id),
    CONSTRAINT ck_workflow_instances_status CHECK (status IN ('PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'RETURNED'))
);

CREATE TABLE IF NOT EXISTS busnexus.workflow_transitions (
    id BIGSERIAL PRIMARY KEY,
    workflow_instance_id BIGINT NOT NULL,
    from_state VARCHAR(50) NOT NULL,
    to_state VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor_user_id BIGINT,
    comment TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_workflow_transitions_instance FOREIGN KEY (workflow_instance_id) REFERENCES busnexus.workflow_instances(id) ON DELETE CASCADE,
    CONSTRAINT fk_workflow_transitions_actor FOREIGN KEY (actor_user_id) REFERENCES busnexus.users(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_workflow_transitions_instance_created ON busnexus.workflow_transitions(workflow_instance_id, created_at);

CREATE TABLE IF NOT EXISTS busnexus.sorting_rule_weights (
    id BIGSERIAL PRIMARY KEY,
    frequency_priority_weight NUMERIC(8,4) NOT NULL,
    stop_popularity_weight NUMERIC(8,4) NOT NULL,
    version_comment VARCHAR(255),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_sorting_rule_weights_frequency CHECK (frequency_priority_weight >= 0),
    CONSTRAINT ck_sorting_rule_weights_popularity CHECK (stop_popularity_weight >= 0)
);
CREATE INDEX IF NOT EXISTS idx_sorting_rule_weights_active_created ON busnexus.sorting_rule_weights(active, created_at DESC);

CREATE TABLE IF NOT EXISTS busnexus.field_dictionaries (
    id BIGSERIAL PRIMARY KEY,
    dictionary_type VARCHAR(100) NOT NULL,
    dictionary_key VARCHAR(100) NOT NULL,
    dictionary_value VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_field_dictionaries_type_key UNIQUE (dictionary_type, dictionary_key)
);

CREATE TABLE IF NOT EXISTS busnexus.cleaning_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(100) NOT NULL,
    field_name VARCHAR(100) NOT NULL,
    rule_expression TEXT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cleaning_rules_rule_code UNIQUE (rule_code)
);

CREATE TABLE IF NOT EXISTS busnexus.integration_jobs (
    id BIGSERIAL PRIMARY KEY,
    source_type VARCHAR(20) NOT NULL,
    status VARCHAR(50) NOT NULL,
    request_payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    result_payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message TEXT,
    created_by BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_integration_jobs_created_by FOREIGN KEY (created_by) REFERENCES busnexus.users(id) ON DELETE SET NULL,
    CONSTRAINT ck_integration_jobs_source_type CHECK (source_type IN ('HTML', 'JSON')),
    CONSTRAINT ck_integration_jobs_status CHECK (status IN ('PENDING', 'PARSING', 'SUCCESS', 'FAILED'))
);
CREATE INDEX IF NOT EXISTS idx_integration_jobs_status_created ON busnexus.integration_jobs(status, created_at DESC);

CREATE TABLE IF NOT EXISTS busnexus.audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    actor_user_id BIGINT,
    trace_id VARCHAR(100),
    details_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_user_id) REFERENCES busnexus.users(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_logs_event_created ON busnexus.audit_logs(event_type, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_trace ON busnexus.audit_logs(trace_id);

CREATE TABLE IF NOT EXISTS busnexus.system_alerts (
    id BIGSERIAL PRIMARY KEY,
    alert_type VARCHAR(100) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    message TEXT NOT NULL,
    details_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ,
    CONSTRAINT ck_system_alerts_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_system_alerts_status CHECK (status IN ('OPEN', 'RESOLVED'))
);
CREATE INDEX IF NOT EXISTS idx_system_alerts_status_created ON busnexus.system_alerts(status, created_at DESC);

COMMENT ON TABLE busnexus.users IS 'Application users authenticated locally on the offline LAN.';
COMMENT ON TABLE busnexus.roles IS 'System roles used for authorization.';
COMMENT ON TABLE busnexus.user_roles IS 'Join table assigning one or more roles to a user.';
COMMENT ON TABLE busnexus.user_sessions IS 'Issued session tokens for authenticated users.';
COMMENT ON TABLE busnexus.routes IS 'Imported bus routes visible to passengers only through search.';
COMMENT ON TABLE busnexus.stops IS 'Imported bus stops and housing-search metadata.';
COMMENT ON TABLE busnexus.route_stops IS 'Ordered route-to-stop mapping for search results and reservations.';
COMMENT ON TABLE busnexus.notification_preferences IS 'Passenger in-platform notification preferences and DND settings.';
COMMENT ON TABLE busnexus.messages IS 'In-platform message center records delivered after queue processing.';
COMMENT ON TABLE busnexus.message_templates IS 'Admin-managed in-platform notification templates.';
COMMENT ON TABLE busnexus.tasks IS 'System-created dispatcher approval tasks.';
COMMENT ON TABLE busnexus.workflow_instances IS 'One simple approval workflow instance per dispatcher task.';
COMMENT ON TABLE busnexus.workflow_transitions IS 'Ordered workflow state transitions for dispatcher tasks.';
COMMENT ON TABLE busnexus.sorting_rule_weights IS 'Admin-managed weights used by passenger search ranking.';
COMMENT ON TABLE busnexus.field_dictionaries IS 'Admin-managed dictionary entries used during import cleaning and normalization.';
COMMENT ON TABLE busnexus.cleaning_rules IS 'Rules used by the integration cleaning pipeline.';
COMMENT ON TABLE busnexus.integration_jobs IS 'Admin-triggered route and stop import jobs.';
COMMENT ON TABLE busnexus.audit_logs IS 'Audit trail for workflow, queue, and system events.';
COMMENT ON TABLE busnexus.system_alerts IS 'Escalation and health alerts for local operations.';

COMMENT ON COLUMN busnexus.users.password_hash IS 'BCrypt password hash for local authentication.';
COMMENT ON COLUMN busnexus.user_sessions.token IS 'Opaque session token returned to the client.';
COMMENT ON COLUMN busnexus.stops.popularity_score IS 'Normalized stop popularity factor used in search sorting.';
COMMENT ON COLUMN busnexus.notification_preferences.remind_before_minutes IS 'Lead time for reminder messages before scheduled reservation start.';
COMMENT ON COLUMN busnexus.messages.event_type IS 'Queue event type that caused the message to be generated.';
COMMENT ON COLUMN busnexus.tasks.payload_json IS 'Structured task payload describing the change or anomaly to review.';
COMMENT ON COLUMN busnexus.tasks.deadline_at IS '24 hour review deadline used for escalation alerts.';
COMMENT ON COLUMN busnexus.workflow_instances.definition_code IS 'Workflow category or template code for the approval flow.';
COMMENT ON COLUMN busnexus.sorting_rule_weights.active IS 'Exactly one active weight row is expected at runtime.';
COMMENT ON COLUMN busnexus.integration_jobs.request_payload_json IS 'Original import request payload reference or content.';
COMMENT ON COLUMN busnexus.integration_jobs.result_payload_json IS 'Pipeline result summary including detected changes or abnormalities.';
COMMENT ON COLUMN busnexus.audit_logs.details_json IS 'Structured event payload persisted for diagnostics and traceability.';
COMMENT ON COLUMN busnexus.system_alerts.details_json IS 'Structured alert context such as task identifiers or queue metrics.';

CREATE TABLE IF NOT EXISTS busnexus.field_mapping_versions (
    id BIGSERIAL PRIMARY KEY,
    integration_job_id BIGINT NOT NULL,
    source_type VARCHAR(20) NOT NULL,
    version_no INT NOT NULL,
    mapping_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_field_mapping_versions_job FOREIGN KEY (integration_job_id) REFERENCES busnexus.integration_jobs(id) ON DELETE CASCADE,
    CONSTRAINT uq_field_mapping_versions_source_version UNIQUE (source_type, version_no)
);
CREATE INDEX IF NOT EXISTS idx_field_mapping_versions_job_created ON busnexus.field_mapping_versions(integration_job_id, created_at DESC);

CREATE TABLE IF NOT EXISTS busnexus.cleaning_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    integration_job_id BIGINT NOT NULL,
    field_name VARCHAR(100) NOT NULL,
    raw_value TEXT,
    normalized_value TEXT,
    source_status VARCHAR(30) NOT NULL,
    rule_code VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_cleaning_audit_logs_job FOREIGN KEY (integration_job_id) REFERENCES busnexus.integration_jobs(id) ON DELETE CASCADE,
    CONSTRAINT ck_cleaning_audit_logs_source_status CHECK (source_status IN ('ORIGINAL', 'NORMALIZED', 'NULL_FILLED', 'INVALID'))
);
CREATE INDEX IF NOT EXISTS idx_cleaning_audit_logs_job_field ON busnexus.cleaning_audit_logs(integration_job_id, field_name);

INSERT INTO busnexus.users(username, password_hash, enabled, created_at, updated_at)
SELECT 'passenger02', '$2a$10$m.RjxUUQZeE18Wpb5KOKOeJe2jPUWJCh99nubyggJGxt5mye.gUv.', TRUE, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM busnexus.users WHERE username = 'passenger02');

INSERT INTO busnexus.users(username, password_hash, enabled, created_at, updated_at)
SELECT 'dispatcher02', '$2a$10$m.RjxUUQZeE18Wpb5KOKOeJe2jPUWJCh99nubyggJGxt5mye.gUv.', TRUE, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM busnexus.users WHERE username = 'dispatcher02');

INSERT INTO busnexus.users(username, password_hash, enabled, created_at, updated_at)
SELECT 'disabled01', '$2a$10$m.RjxUUQZeE18Wpb5KOKOeJe2jPUWJCh99nubyggJGxt5mye.gUv.', FALSE, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM busnexus.users WHERE username = 'disabled01');

INSERT INTO busnexus.user_roles(user_id, role_id)
SELECT u.id, r.id
FROM busnexus.users u
JOIN busnexus.roles r ON r.code = 'PASSENGER'
WHERE u.username IN ('passenger02', 'disabled01')
  AND NOT EXISTS (
      SELECT 1 FROM busnexus.user_roles ur
      WHERE ur.user_id = u.id AND ur.role_id = r.id
  );

INSERT INTO busnexus.user_roles(user_id, role_id)
SELECT u.id, r.id
FROM busnexus.users u
JOIN busnexus.roles r ON r.code = 'DISPATCHER'
WHERE u.username = 'dispatcher02'
  AND NOT EXISTS (
      SELECT 1 FROM busnexus.user_roles ur
      WHERE ur.user_id = u.id AND ur.role_id = r.id
  );

INSERT INTO busnexus.notification_preferences(user_id, enabled, dnd_enabled, dnd_start, dnd_end, remind_before_minutes, updated_at)
SELECT u.id, TRUE, TRUE, TIME '22:00:00', TIME '07:00:00', 10, NOW()
FROM busnexus.users u
WHERE u.username = 'passenger02'
  AND NOT EXISTS (
      SELECT 1 FROM busnexus.notification_preferences p
      WHERE p.user_id = u.id
  );

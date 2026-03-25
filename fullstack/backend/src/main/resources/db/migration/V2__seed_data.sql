INSERT INTO busnexus.roles(code, name)
VALUES
    ('PASSENGER', 'Passenger'),
    ('DISPATCHER', 'Dispatcher'),
    ('ADMIN', 'Administrator')
ON CONFLICT (code) DO NOTHING;

INSERT INTO busnexus.sorting_rule_weights(frequency_priority_weight, stop_popularity_weight, version_comment, active, created_at)
VALUES
    (0.6000, 0.4000, 'Bootstrap default', TRUE, NOW())
ON CONFLICT DO NOTHING;

INSERT INTO busnexus.message_templates(code, title, body, sensitivity_level, enabled, created_at, updated_at)
VALUES
    ('RESERVATION_SUCCESS', 'Reservation successful', 'Your reservation has been confirmed for route {routeNumber} at {stopName}.', 'LOW', TRUE, NOW(), NOW()),
    ('REMINDER_UPCOMING', 'Reminder', 'Your reservation for route {routeNumber} at {stopName} starts in {minutes} minutes.', 'LOW', TRUE, NOW(), NOW()),
    ('MISSED_CHECKIN', 'Missed check-in', 'You missed the scheduled start for route {routeNumber} at {stopName}.', 'MEDIUM', TRUE, NOW(), NOW()),
    ('WORKFLOW_ESCALATION', 'Workflow escalation', 'A dispatcher task exceeded the 24 hour review limit.', 'MEDIUM', TRUE, NOW(), NOW()),
    ('ADMIN_CHANGE_PENDING_APPROVAL', 'Configuration update pending approval', 'An administrator submitted {changeType} that now requires dispatcher approval.', 'MEDIUM', TRUE, NOW(), NOW())
ON CONFLICT (code) DO NOTHING;

INSERT INTO busnexus.users(username, password_hash, enabled, created_at, updated_at)
VALUES
    ('passenger01', '$2a$10$m.RjxUUQZeE18Wpb5KOKOeJe2jPUWJCh99nubyggJGxt5mye.gUv.', TRUE, NOW(), NOW()),
    ('dispatcher01', '$2a$10$m.RjxUUQZeE18Wpb5KOKOeJe2jPUWJCh99nubyggJGxt5mye.gUv.', TRUE, NOW(), NOW()),
    ('admin01', '$2a$10$m.RjxUUQZeE18Wpb5KOKOeJe2jPUWJCh99nubyggJGxt5mye.gUv.', TRUE, NOW(), NOW())
ON CONFLICT (username) DO NOTHING;

INSERT INTO busnexus.user_roles(user_id, role_id)
SELECT u.id, r.id
FROM busnexus.users u
JOIN busnexus.roles r ON r.code = 'PASSENGER'
WHERE u.username = 'passenger01'
ON CONFLICT (user_id, role_id) DO NOTHING;

INSERT INTO busnexus.user_roles(user_id, role_id)
SELECT u.id, r.id
FROM busnexus.users u
JOIN busnexus.roles r ON r.code = 'DISPATCHER'
WHERE u.username = 'dispatcher01'
ON CONFLICT (user_id, role_id) DO NOTHING;

INSERT INTO busnexus.user_roles(user_id, role_id)
SELECT u.id, r.id
FROM busnexus.users u
JOIN busnexus.roles r ON r.code = 'ADMIN'
WHERE u.username = 'admin01'
ON CONFLICT (user_id, role_id) DO NOTHING;

INSERT INTO busnexus.routes(route_number, route_name, enabled, created_at)
VALUES
    ('12', 'Central Loop', TRUE, NOW()),
    ('23', 'West Connector', TRUE, NOW())
ON CONFLICT (route_number) DO NOTHING;

INSERT INTO busnexus.stops(stop_name, stop_name_pinyin, address, residential_area_name, apartment_type, area_m2, price_yuan_month, popularity_score, enabled, created_at)
VALUES
    ('Central Park Stop', 'zhongxinyuanzhan', 'Central Avenue 1', 'Central Park', 'STUDIO', 35.00, 3000.00, 0.8700, TRUE, NOW()),
    ('River East Stop', 'hedongzhan', 'River Road 28', 'River East', 'ONE_BEDROOM', 56.00, 4200.00, 0.6200, TRUE, NOW())
ON CONFLICT DO NOTHING;

INSERT INTO busnexus.route_stops(route_id, stop_id, sequence_no)
SELECT r.id, s.id, 1
FROM busnexus.routes r
JOIN busnexus.stops s ON s.stop_name = 'Central Park Stop'
WHERE r.route_number = '12'
ON CONFLICT (route_id, stop_id) DO NOTHING;

INSERT INTO busnexus.route_stops(route_id, stop_id, sequence_no)
SELECT r.id, s.id, 2
FROM busnexus.routes r
JOIN busnexus.stops s ON s.stop_name = 'Central Park Stop'
WHERE r.route_number = '23'
ON CONFLICT (route_id, stop_id) DO NOTHING;

INSERT INTO busnexus.route_stops(route_id, stop_id, sequence_no)
SELECT r.id, s.id, 1
FROM busnexus.routes r
JOIN busnexus.stops s ON s.stop_name = 'River East Stop'
WHERE r.route_number = '23'
ON CONFLICT (route_id, stop_id) DO NOTHING;

INSERT INTO busnexus.notification_preferences(user_id, enabled, dnd_enabled, dnd_start, dnd_end, remind_before_minutes, updated_at)
SELECT u.id, TRUE, TRUE, '22:00:00', '07:00:00', 10, NOW()
FROM busnexus.users u
WHERE u.username = 'passenger01'
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO busnexus.messages(user_id, title, content, sensitivity_level, status, event_type, created_at, read_at)
SELECT u.id, 'Reservation successful', 'Your reservation has been confirmed for route 12 at Central Park Stop.', 'LOW', 'UNREAD', 'RESERVATION_CREATED', NOW() - INTERVAL '2 hours', NULL
FROM busnexus.users u
WHERE u.username = 'passenger01';

INSERT INTO busnexus.messages(user_id, title, content, sensitivity_level, status, event_type, created_at, read_at)
SELECT u.id, 'Reminder', 'Your reservation for route 12 at Central Park Stop starts in 10 minutes.', 'LOW', 'UNREAD', 'REMINDER_UPCOMING', NOW() - INTERVAL '30 minutes', NULL
FROM busnexus.users u
WHERE u.username = 'passenger01';

INSERT INTO busnexus.tasks(category, status, title, payload_json, assigned_to, submitted_by, submitted_at, updated_at, deadline_at)
SELECT 'DATA_IMPORT_CHANGE', 'PENDING', 'Imported route and stop changes awaiting dispatcher review', '{"integrationJobId":1,"changeType":"IMPORT_DATA_CHANGE"}'::jsonb, d.id, a.id, NOW() - INTERVAL '2 hours', NOW() - INTERVAL '2 hours', NOW() + INTERVAL '22 hours'
FROM busnexus.users d, busnexus.users a
WHERE d.username = 'dispatcher01' AND a.username = 'admin01'
LIMIT 1;

INSERT INTO busnexus.tasks(category, status, title, payload_json, assigned_to, submitted_by, submitted_at, updated_at, deadline_at)
SELECT 'ABNORMAL_CLEANING_RESULT', 'UNDER_REVIEW', 'Abnormal cleaning result detected during import', '{"integrationJobId":1,"changeType":"ABNORMAL_CLEANING_RESULT"}'::jsonb, d.id, a.id, NOW() - INTERVAL '5 hours', NOW() - INTERVAL '1 hour', NOW() + INTERVAL '19 hours'
FROM busnexus.users d, busnexus.users a
WHERE d.username = 'dispatcher01' AND a.username = 'admin01'
LIMIT 1;

INSERT INTO busnexus.workflow_instances(task_id, definition_code, status, created_at, updated_at)
SELECT t.id, t.category, t.status, t.submitted_at, t.updated_at
FROM busnexus.tasks t
WHERE NOT EXISTS (
    SELECT 1 FROM busnexus.workflow_instances wi WHERE wi.task_id = t.id
);

INSERT INTO busnexus.workflow_transitions(workflow_instance_id, from_state, to_state, action, actor_user_id, comment, created_at)
SELECT wi.id, 'NEW', 'PENDING', 'SYSTEM_CREATE', NULL, 'Seeded system-created approval task', wi.created_at
FROM busnexus.workflow_instances wi
JOIN busnexus.tasks t ON t.id = wi.task_id
WHERE t.status = 'PENDING'
  AND NOT EXISTS (
      SELECT 1 FROM busnexus.workflow_transitions wt WHERE wt.workflow_instance_id = wi.id
  );

INSERT INTO busnexus.workflow_transitions(workflow_instance_id, from_state, to_state, action, actor_user_id, comment, created_at)
SELECT wi.id, 'NEW', 'PENDING', 'SYSTEM_CREATE', NULL, 'Seeded system-created approval task', wi.created_at
FROM busnexus.workflow_instances wi
JOIN busnexus.tasks t ON t.id = wi.task_id
WHERE t.status = 'UNDER_REVIEW'
  AND NOT EXISTS (
      SELECT 1 FROM busnexus.workflow_transitions wt WHERE wt.workflow_instance_id = wi.id
  );

INSERT INTO busnexus.workflow_transitions(workflow_instance_id, from_state, to_state, action, actor_user_id, comment, created_at)
SELECT wi.id, 'PENDING', 'UNDER_REVIEW', 'START_REVIEW', d.id, 'Dispatcher started seeded review', t.updated_at
FROM busnexus.workflow_instances wi
JOIN busnexus.tasks t ON t.id = wi.task_id
JOIN busnexus.users d ON d.username = 'dispatcher01'
WHERE t.status = 'UNDER_REVIEW'
  AND NOT EXISTS (
      SELECT 1 FROM busnexus.workflow_transitions wt
      WHERE wt.workflow_instance_id = wi.id
        AND wt.to_state = 'UNDER_REVIEW'
  );

INSERT INTO busnexus.field_dictionaries(dictionary_type, dictionary_key, dictionary_value, enabled)
VALUES
    ('APARTMENT_TYPE', 'STUDIO', 'Studio', TRUE),
    ('APARTMENT_TYPE', 'ONE_BEDROOM', 'One Bedroom', TRUE)
ON CONFLICT (dictionary_type, dictionary_key) DO NOTHING;

INSERT INTO busnexus.cleaning_rules(rule_code, field_name, rule_expression, enabled, created_at)
VALUES
    ('AREA_UNIT_STANDARD', 'area_m2', 'normalize_to_m2', TRUE, NOW()),
    ('PRICE_UNIT_STANDARD', 'price_yuan_month', 'normalize_to_yuan_per_month', TRUE, NOW())
ON CONFLICT (rule_code) DO NOTHING;

INSERT INTO busnexus.integration_jobs(source_type, status, request_payload_json, result_payload_json, error_message, created_by, created_at, updated_at)
SELECT 'JSON', 'SUCCESS', '{"source":"seed"}'::jsonb, '{"parsed":true,"cleaned":true,"changesDetected":true,"abnormalCleaningDetected":true}'::jsonb, NULL, a.id, NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
FROM busnexus.users a
WHERE a.username = 'admin01'
LIMIT 1;

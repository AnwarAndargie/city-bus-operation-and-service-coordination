UPDATE busnexus.cleaning_rules
SET field_name = 'area'
WHERE field_name = 'area_m2';

UPDATE busnexus.cleaning_rules
SET field_name = 'price'
WHERE field_name = 'price_yuan_month';

INSERT INTO busnexus.cleaning_rules(rule_code, field_name, rule_expression, enabled, created_at)
SELECT 'AREA_UNIT_STANDARD', 'area', 'normalize_to_m2', TRUE, NOW()
WHERE NOT EXISTS (
    SELECT 1
    FROM busnexus.cleaning_rules
    WHERE rule_code = 'AREA_UNIT_STANDARD'
);

INSERT INTO busnexus.cleaning_rules(rule_code, field_name, rule_expression, enabled, created_at)
SELECT 'PRICE_UNIT_STANDARD', 'price', 'normalize_to_yuan_per_month', TRUE, NOW()
WHERE NOT EXISTS (
    SELECT 1
    FROM busnexus.cleaning_rules
    WHERE rule_code = 'PRICE_UNIT_STANDARD'
);

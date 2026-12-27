-- One active license per user.
-- Predicate uses only immutable column condition (is_active = true) because PostgreSQL
-- rejects non-IMMUTABLE functions like CURRENT_TIMESTAMP inside partial index predicates.
DELETE FROM licenses
WHERE id NOT IN (
    SELECT MIN(id)
    FROM licenses
    WHERE is_active = true
    GROUP BY user_id
)
AND is_active = true;

CREATE UNIQUE INDEX IF NOT EXISTS uk_active_license_per_user
    ON licenses(user_id)
    WHERE is_active = true;

-- Dedupe and unique device binding by user/device.
DELETE FROM device_bindings
WHERE id NOT IN (
    SELECT MIN(id)
    FROM device_bindings
    GROUP BY user_id, device_id
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_device_binding_user_device
    ON device_bindings(user_id, device_id);

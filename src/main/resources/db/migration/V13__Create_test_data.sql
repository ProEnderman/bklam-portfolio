-- Synthetic demo tenant and demo accounts (reserved .test domain, no real mailboxes).
-- '!locked' is not a bcrypt hash, so nobody can sign in with these rows as shipped.
-- For local development, DemoUsersSeeder sets a password taken from SEED_DEMO_USERS_PASSWORD.
INSERT INTO restaurants (name, created_at, updated_at)
VALUES ('Test Restaurant', now(), now())
ON CONFLICT DO NOTHING;

-- V14 renames users.email to users.username.
INSERT INTO users (email, password_hash, role, restaurant_id, first_name, last_name, is_active, created_at, updated_at)
VALUES ('headadmin@demo.test', '!locked', 'HEAD_ADMIN', NULL, 'Head', 'Admin', TRUE, now(), now())
ON CONFLICT DO NOTHING;

INSERT INTO users (email, password_hash, role, restaurant_id, first_name, last_name, is_active, created_at, updated_at)
SELECT 'admin@demo.test', '!locked', 'ADMIN', r.id, 'Restaurant', 'Admin', TRUE, now(), now()
FROM restaurants r
WHERE r.name = 'Test Restaurant'
ON CONFLICT DO NOTHING;

INSERT INTO users (email, password_hash, role, restaurant_id, first_name, last_name, is_active, created_at, updated_at)
SELECT 'worker@demo.test', '!locked', 'REGULAR_WORKER', r.id, 'Regular', 'Worker', TRUE, now(), now()
FROM restaurants r
WHERE r.name = 'Test Restaurant'
ON CONFLICT DO NOTHING;

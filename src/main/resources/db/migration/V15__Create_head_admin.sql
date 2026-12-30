-- Platform-level demo HEAD_ADMIN. Locked as shipped; see V13 and DemoUsersSeeder.
INSERT INTO users (username, password_hash, role, restaurant_id, first_name, last_name, is_active, created_at, updated_at)
VALUES ('headadmin-primary@local.test', '!locked', 'HEAD_ADMIN', NULL, 'Head', 'Admin', TRUE, now(), now())
ON CONFLICT (username) DO NOTHING;

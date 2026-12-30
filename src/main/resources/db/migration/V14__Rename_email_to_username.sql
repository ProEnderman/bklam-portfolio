-- Переименовываем колонку email в username
ALTER TABLE users RENAME COLUMN email TO username;

-- Переименовываем индекс
DROP INDEX IF EXISTS idx_users_email;
CREATE INDEX idx_users_username ON users(username);

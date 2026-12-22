ALTER TABLE users ADD COLUMN first_name VARCHAR(100);
ALTER TABLE users ADD COLUMN last_name VARCHAR(100);
UPDATE users SET first_name = username, last_name = 'Account';
ALTER TABLE users MODIFY COLUMN first_name VARCHAR(100) NOT NULL;
ALTER TABLE users MODIFY COLUMN last_name VARCHAR(100) NOT NULL;

-- Sign in with Google. A Google account is matched by its stable "sub" id, never by email alone,
-- since a Google account's email can change.
ALTER TABLE users ADD COLUMN google_sub VARCHAR(255) UNIQUE;

-- Accounts created through Google have no password until the teacher sets one with "forgot password".
ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE users ADD CONSTRAINT users_can_sign_in CHECK (password_hash IS NOT NULL OR google_sub IS NOT NULL);

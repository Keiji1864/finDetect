ALTER TABLE sessions
  ADD COLUMN previous_refresh_hash char(64),
  ADD COLUMN previous_refresh_until timestamptz,
  ADD COLUMN rotation_nonce varchar(43);
CREATE UNIQUE INDEX sessions_previous_refresh ON sessions(previous_refresh_hash)
  WHERE previous_refresh_hash IS NOT NULL;

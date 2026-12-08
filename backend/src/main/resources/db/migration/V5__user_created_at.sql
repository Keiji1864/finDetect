-- Registration date shown to the client; existing accounts get the migration time as the best known bound.
ALTER TABLE users ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();
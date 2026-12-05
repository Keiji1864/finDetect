-- Run as the existing database owner or PostgreSQL administrator, after Flyway.
-- Set the password separately with psql: \password findetect_app
\set ON_ERROR_STOP on
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'findetect_app') THEN
        CREATE ROLE findetect_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
    END IF;
END $$;

BEGIN;
GRANT USAGE ON SCHEMA public TO findetect_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON
    users, sessions, categories, accounts, transactions, balance_adjustments,
    balance_confirmations, activity_days, xp_state, achievement_state,
    achievement_transaction_facts, xp_events, achievements, personal_settings,
    forecast_plans, forecast_days, forecast_balances, password_requests,
    password_attempts, password_grants, password_mail, api_rate_events,
    registration_codes, registration_failures
TO findetect_app;
GRANT USAGE ON SEQUENCE password_attempts_id_seq, password_mail_id_seq, api_rate_events_id_seq TO findetect_app;
-- Applies to a dedicated FinDetect database. Existing owners retain their ownership privileges.
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
COMMIT;

ALTER TABLE identity_events ADD COLUMN mfa_failure BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_events_account_mfa_fail
    ON identity_events (account_id, mfa_failure, event_timestamp);

ALTER TABLE security_alerts ADD COLUMN associated_events TEXT;
ALTER TABLE security_alerts ADD COLUMN risk_score DOUBLE PRECISION;

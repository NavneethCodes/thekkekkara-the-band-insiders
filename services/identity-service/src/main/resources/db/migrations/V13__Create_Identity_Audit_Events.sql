CREATE TABLE identity_audit_events (
    event_id BIGSERIAL PRIMARY KEY,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actor_user_id BIGINT NOT NULL,
    action VARCHAR(80) NOT NULL,
    target_id BIGINT NOT NULL,
    band_id BIGINT,
    related_user_id BIGINT,
    role_id BIGINT
);

CREATE INDEX idx_identity_audit_occurred_at ON identity_audit_events (occurred_at);
CREATE INDEX idx_identity_audit_band_id ON identity_audit_events (band_id);

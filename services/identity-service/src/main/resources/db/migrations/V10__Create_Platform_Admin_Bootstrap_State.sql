CREATE TABLE platform_admin_bootstrap (
    singleton_id SMALLINT PRIMARY KEY CHECK (singleton_id = 1),
    provisioned_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

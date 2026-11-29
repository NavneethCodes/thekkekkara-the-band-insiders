ALTER TABLE bands ADD CONSTRAINT uq_band_name UNIQUE (band_name);

ALTER TABLE roles ALTER COLUMN role_description TYPE VARCHAR(255);
ALTER TABLE roles ADD CONSTRAINT uq_role_band_and_id UNIQUE (band_id, role_id);

ALTER TABLE band_memberships ADD CONSTRAINT fk_membership_band_role
    FOREIGN KEY (band_id, role_id) REFERENCES roles(band_id, role_id);

CREATE INDEX idx_memberships_band_id ON band_memberships (band_id);
CREATE INDEX idx_memberships_role_id ON band_memberships (role_id);

-- Preserve the originally applied V4 migration; evolve its schema forward.
ALTER TABLE band_memberships RENAME COLUMN id TO membership_id;
ALTER SEQUENCE band_memberships_id_seq RENAME TO band_memberships_membership_id_seq;

ALTER TABLE band_memberships DROP CONSTRAINT fk_membership_band;
ALTER TABLE band_memberships ADD CONSTRAINT fk_membership_band
    FOREIGN KEY (band_id) REFERENCES bands(band_id) ON DELETE CASCADE;

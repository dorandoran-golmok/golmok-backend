ALTER TABLE chain_anchor
    ADD COLUMN published_at       TIMESTAMPTZ,
    ADD COLUMN publish_attempts   INTEGER     NOT NULL DEFAULT 0,
    ADD COLUMN last_publish_error VARCHAR(40),
    ADD CONSTRAINT ck_chain_anchor_publish_attempts CHECK (publish_attempts >= 0),
    ADD CONSTRAINT ck_chain_anchor_last_publish_error
        CHECK (last_publish_error IS NULL OR last_publish_error ~ '^[a-z0-9_]+$');

CREATE INDEX ix_chain_anchor_unpublished ON chain_anchor (anchor_date) WHERE published_at IS NULL;

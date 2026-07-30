CREATE TABLE url_mappings (
                              id BIGSERIAL PRIMARY KEY,

                              short_code VARCHAR(64) NOT NULL,
                              original_url VARCHAR(2048) NOT NULL,

                              click_count BIGINT NOT NULL DEFAULT 0,

                              created_at TIMESTAMPTZ NOT NULL,
                              last_accessed_at TIMESTAMPTZ,
                              expiry_at TIMESTAMPTZ,

                              active BOOLEAN NOT NULL DEFAULT TRUE,

                              version BIGINT NOT NULL DEFAULT 0,

                              CONSTRAINT uk_url_mappings_short_code UNIQUE (short_code)
);

CREATE INDEX idx_url_mappings_short_code
    ON url_mappings (short_code);

CREATE INDEX idx_url_mappings_active
    ON url_mappings (active);

CREATE INDEX idx_url_mappings_expiry_at
    ON url_mappings (expiry_at);

CREATE INDEX idx_url_mappings_active_expiry_at
    ON url_mappings (active, expiry_at);
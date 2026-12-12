CREATE TABLE momken.patient_sync_consents (
    user_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
    scope TEXT NOT NULL CHECK (scope IN ('profile','medical_records','medications','appointments','measurements','journal','activity')),
    purpose TEXT NOT NULL CHECK (length(btrim(purpose)) BETWEEN 1 AND 200),
    policy_version SMALLINT NOT NULL,
    granted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at TIMESTAMPTZ,
    PRIMARY KEY (user_id, scope)
);

CREATE TABLE momken.patient_encrypted_sync_snapshots (
    user_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
    scope TEXT NOT NULL CHECK (scope IN ('profile','medical_records','medications','appointments','measurements','journal','activity')),
    revision BIGINT NOT NULL CHECK (revision > 0),
    payload BYTEA NOT NULL CHECK (octet_length(payload) BETWEEN 1 AND 33554432),
    payload_sha256 CHAR(64) NOT NULL CHECK (payload_sha256 ~ '^[0-9a-f]{64}$'),
    purpose TEXT NOT NULL CHECK (length(btrim(purpose)) BETWEEN 1 AND 200),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, scope)
);

CREATE TABLE momken.patient_sync_idempotency (
    user_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
    scope TEXT NOT NULL CHECK (scope IN ('profile','medical_records','medications','appointments','measurements','journal','activity')),
    idempotency_key UUID NOT NULL,
    payload_sha256 CHAR(64) NOT NULL CHECK (payload_sha256 ~ '^[0-9a-f]{64}$'),
    purpose TEXT NOT NULL CHECK (length(btrim(purpose)) BETWEEN 1 AND 200),
    revision BIGINT NOT NULL CHECK (revision > 0),
    committed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, scope, idempotency_key)
);

CREATE INDEX patient_sync_idempotency_committed_idx
    ON momken.patient_sync_idempotency(user_id, committed_at DESC);

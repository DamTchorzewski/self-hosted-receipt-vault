-- Accounts, spaces and who may see what (module `spaces`, docs/architecture.md).

CREATE TABLE user_account
(
    id             UUID PRIMARY KEY,
    email          TEXT                     NOT NULL,
    display_name   TEXT                     NOT NULL,
    -- Argon2id hash in Spring Security's {argon2} format; NULL for an account that signs in only with OIDC.
    password_hash  TEXT,
    instance_admin BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT user_account_email_lower CHECK (email = lower(email))
);
CREATE UNIQUE INDEX user_account_email_uq ON user_account (email);

-- A user signed in through an OpenID Connect provider, by the provider's stable subject.
CREATE TABLE oidc_identity
(
    issuer     TEXT                     NOT NULL,
    subject    TEXT                     NOT NULL,
    user_id    UUID                     NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (issuer, subject)
);
CREATE INDEX oidc_identity_user_idx ON oidc_identity (user_id);

CREATE TABLE space
(
    id         UUID PRIMARY KEY,
    name       TEXT                     NOT NULL,
    currency   TEXT                     NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE membership
(
    space_id  UUID                     NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    user_id   UUID                     NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    role      TEXT                     NOT NULL CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER')),
    joined_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (space_id, user_id)
);
CREATE INDEX membership_user_idx ON membership (user_id);

-- A link that lets one person join a space with a role; only the SHA-256 of the token is stored.
CREATE TABLE invitation
(
    id          UUID PRIMARY KEY,
    space_id    UUID                     NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    role        TEXT                     NOT NULL CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER')),
    token_hash  TEXT                     NOT NULL UNIQUE,
    created_by  UUID                     NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_by UUID REFERENCES user_account (id) ON DELETE SET NULL,
    accepted_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX invitation_space_idx ON invitation (space_id);

-- Personal API tokens for scripts; only the SHA-256 of the token is stored.
CREATE TABLE api_token
(
    id           UUID PRIMARY KEY,
    user_id      UUID                     NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    name         TEXT                     NOT NULL,
    token_hash   TEXT                     NOT NULL UNIQUE,
    prefix       TEXT                     NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    last_used_at TIMESTAMP WITH TIME ZONE,
    expires_at   TIMESTAMP WITH TIME ZONE
);
CREATE INDEX api_token_user_idx ON api_token (user_id);

-- Sessions of Spring Session JDBC 4.2 (schema-postgresql.sql), so a restart or an update signs nobody out.
CREATE TABLE spring_session
(
    primary_id            CHAR(36) NOT NULL,
    session_id            CHAR(36) NOT NULL,
    creation_time         BIGINT   NOT NULL,
    last_access_time      BIGINT   NOT NULL,
    max_inactive_interval INT      NOT NULL,
    expiry_time           BIGINT   NOT NULL,
    principal_name        VARCHAR(100),
    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
);
CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes
(
    session_primary_id CHAR(36)     NOT NULL,
    attribute_name     VARCHAR(200) NOT NULL,
    attribute_bytes    BYTEA        NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);

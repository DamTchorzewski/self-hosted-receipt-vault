-- Documents: the files a space keeps, their text and the search index (module `documents`, ADR 0007).

-- Polish has no stemmer in PostgreSQL: Polish words are indexed as they are, without accents (`simple` + unaccent),
-- next to English stems. unaccent is a trusted extension, so the database owner may create it.
CREATE EXTENSION IF NOT EXISTS unaccent;

-- unaccent() is only STABLE (its dictionary could change); with the dictionary named it is safe to treat as
-- IMMUTABLE, which an index and a generated column need.
CREATE FUNCTION ownledger_unaccent(value TEXT) RETURNS TEXT
    LANGUAGE sql
    IMMUTABLE
    PARALLEL SAFE
    STRICT
RETURN public.unaccent('public.unaccent'::regdictionary, value);

-- What full-text search matches: the title and tags weigh most, then English stems of the text, then its words.
CREATE FUNCTION document_search_vector(title TEXT, tags TEXT[], content TEXT) RETURNS tsvector
    LANGUAGE sql
    IMMUTABLE
    PARALLEL SAFE
RETURN setweight(to_tsvector('simple', ownledger_unaccent(coalesce(title, ''))), 'A')
    || setweight(to_tsvector('simple', ownledger_unaccent(coalesce(array_to_string(tags, ' '), ''))), 'A')
    || setweight(to_tsvector('english', coalesce(content, '')), 'C')
    || setweight(to_tsvector('simple', ownledger_unaccent(coalesce(content, ''))), 'D');

CREATE TABLE document
(
    id            UUID PRIMARY KEY,
    space_id      UUID                     NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    title         TEXT                     NOT NULL,
    kind          TEXT                     NOT NULL CHECK (kind IN ('RECEIPT', 'INVOICE', 'WARRANTY', 'MANUAL', 'OTHER')),
    original_name TEXT                     NOT NULL,
    content_type  TEXT                     NOT NULL,
    size_bytes    BIGINT                   NOT NULL CHECK (size_bytes > 0),
    -- Hex SHA-256 of the file; the blob key is derived from it, and a space keeps a file once.
    sha256        TEXT                     NOT NULL CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    status        TEXT                     NOT NULL CHECK (status IN ('PROCESSING', 'READY', 'FAILED')),
    page_count    INTEGER,
    -- Where the text came from: the PDF's own text layer, OCR, or nowhere (no text found).
    text_source   TEXT CHECK (text_source IN ('TEXT_LAYER', 'OCR', 'NONE')),
    content       TEXT,
    has_thumbnail BOOLEAN                  NOT NULL DEFAULT FALSE,
    failure       TEXT,
    tags          TEXT[]                   NOT NULL DEFAULT '{}',
    uploaded_by   UUID                     REFERENCES user_account (id) ON DELETE SET NULL,
    uploaded_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    processed_at  TIMESTAMP WITH TIME ZONE,
    search_vector tsvector GENERATED ALWAYS AS (document_search_vector(title, tags, content)) STORED
);
CREATE UNIQUE INDEX document_space_sha256_uq ON document (space_id, sha256);
CREATE INDEX document_space_uploaded_idx ON document (space_id, uploaded_at DESC);
CREATE INDEX document_search_idx ON document USING gin (search_vector);
CREATE INDEX document_tags_idx ON document USING gin (tags);

-- The job queue of db-scheduler (ADR 0002): reading a document runs here, survives restarts and is retried.
CREATE TABLE scheduled_tasks
(
    task_name            TEXT                     NOT NULL,
    task_instance        TEXT                     NOT NULL,
    task_data            BYTEA,
    execution_time       TIMESTAMP WITH TIME ZONE NOT NULL,
    picked               BOOLEAN                  NOT NULL,
    picked_by            TEXT,
    last_success         TIMESTAMP WITH TIME ZONE,
    last_failure         TIMESTAMP WITH TIME ZONE,
    consecutive_failures INTEGER,
    last_heartbeat       TIMESTAMP WITH TIME ZONE,
    version              BIGINT                   NOT NULL,
    priority             SMALLINT,
    PRIMARY KEY (task_name, task_instance)
);
CREATE INDEX scheduled_tasks_execution_time_idx ON scheduled_tasks (execution_time);
CREATE INDEX scheduled_tasks_last_heartbeat_idx ON scheduled_tasks (last_heartbeat);
CREATE INDEX scheduled_tasks_priority_execution_time_idx ON scheduled_tasks (priority DESC, execution_time ASC);

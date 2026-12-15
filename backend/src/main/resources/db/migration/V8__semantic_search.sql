-- Semantic search (ADR 0011): one embedding per document from the local model, in pgvector. The vector has no fixed
-- size because it depends on the model; rows of another model are left out of a search and embedded again.

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE document_embedding
(
    document_id UUID PRIMARY KEY REFERENCES document (id) ON DELETE CASCADE,
    space_id    UUID        NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    -- the confirmed details that join the text: shop, product, the date of purchase
    details     TEXT CHECK (length(details) <= 2000),
    bought_on   DATE,
    -- the day a time phrase ("last spring") is compared with: the purchase, else the upload
    dated_on    DATE,
    model       TEXT,
    embedding   vector,
    -- the text or the details changed since the embedding was made (or there is none yet)
    stale       BOOLEAN     NOT NULL,
    attempts    INTEGER     NOT NULL DEFAULT 0,
    error       TEXT,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX document_embedding_space ON document_embedding (space_id, model);
CREATE INDEX document_embedding_stale ON document_embedding (updated_at) WHERE stale;

-- Documents read before this version are embedded by the sweep once a model is set up.
INSERT INTO document_embedding (document_id, space_id, details, bought_on, dated_on, stale, updated_at)
SELECT d.id,
       d.space_id,
       CASE WHEN e.vendor IS NOT NULL THEN 'Shop: ' || e.vendor || '.' END,
       e.bought_on,
       coalesce(e.bought_on, (d.uploaded_at AT TIME ZONE 'UTC')::date),
       true,
       now()
FROM document d
         LEFT JOIN extraction e ON e.document_id = d.id AND e.status = 'CONFIRMED'
WHERE d.status = 'READY';

-- Extraction (ADR 0008): what was read from a document, field by field, and the corrections a space made.

-- One row per document, removed with it. `fields` is the JSON of every field with its confidence, source and
-- reason; the columns next to it repeat what lists and the review queue sort and show.
CREATE TABLE extraction
(
    document_id  UUID PRIMARY KEY REFERENCES document (id) ON DELETE CASCADE,
    space_id     UUID        NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    status       TEXT        NOT NULL CHECK (status IN ('TO_REVIEW', 'CONFIRMED', 'FAILED')),
    fields       TEXT        NOT NULL,
    lowest       TEXT        NOT NULL CHECK (lowest IN ('HIGH', 'CHECK', 'LOW')),
    vendor       TEXT,
    bought_on    DATE,
    total        NUMERIC(14, 2),
    currency     TEXT,
    method       TEXT        NOT NULL CHECK (method IN ('RULES', 'RULES_AND_AI')),
    model        TEXT,
    note         TEXT,
    extracted_at TIMESTAMPTZ NOT NULL,
    confirmed_at TIMESTAMPTZ,
    confirmed_by UUID REFERENCES user_account (id) ON DELETE SET NULL
);

CREATE INDEX extraction_review ON extraction (space_id, status, extracted_at DESC);

-- A value a member changed: kept as an example for the local AI and as the space's memory of shop names.
CREATE TABLE extraction_correction
(
    id          UUID PRIMARY KEY,
    space_id    UUID        NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    document_id UUID REFERENCES document (id) ON DELETE SET NULL,
    field       TEXT        NOT NULL,
    found       TEXT,
    corrected   TEXT        NOT NULL,
    tax_id      TEXT,
    created_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX extraction_correction_space ON extraction_correction (space_id, field, created_at DESC);

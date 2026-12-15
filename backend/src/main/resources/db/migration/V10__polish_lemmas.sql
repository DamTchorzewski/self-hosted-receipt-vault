-- Polish words found in any form (ADR 0007): documents keep the dictionary forms (lemmas, from Morfologik) of their
-- words, and search matches them as well as the words themselves. Documents from before this version get their
-- lemmas from a one-off pass at start-up (`lemmatized` is false until then).
ALTER TABLE document ADD COLUMN lemmas TEXT;
ALTER TABLE document ADD COLUMN lemmatized BOOLEAN NOT NULL DEFAULT FALSE;

CREATE FUNCTION document_search_vector(title TEXT, tags TEXT[], content TEXT, lemmas TEXT) RETURNS tsvector
    LANGUAGE sql
    IMMUTABLE
    PARALLEL SAFE
RETURN document_search_vector(title, tags, content)
    || setweight(to_tsvector('simple', ownledger_unaccent(coalesce(lemmas, ''))), 'D');

DROP INDEX document_search_idx;
ALTER TABLE document DROP COLUMN search_vector;
ALTER TABLE document
    ADD COLUMN search_vector tsvector GENERATED ALWAYS AS (document_search_vector(title, tags, content, lemmas)) STORED;
CREATE INDEX document_search_idx ON document USING gin (search_vector);

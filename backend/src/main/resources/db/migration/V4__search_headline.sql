-- Marks matched words in search snippets. The query is built from unaccented words ("pila"), so the snippet's
-- text has to be unaccented the same way while it is compared, yet shown as written ("Piła"). A copy of `simple`
-- that passes every word through the unaccent dictionary first does that inside ts_headline.
CREATE TEXT SEARCH CONFIGURATION ownledger_simple_unaccent (COPY = simple);

ALTER TEXT SEARCH CONFIGURATION ownledger_simple_unaccent
    ALTER MAPPING FOR asciiword, asciihword, hword_asciipart, word, hword, hword_part
    WITH public.unaccent, simple;

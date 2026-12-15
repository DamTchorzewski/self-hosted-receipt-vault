-- Coverage periods (warranties, statutory warranty, insurance, inspections, service) and the reminders sent about
-- them (ADR 0010).

CREATE TABLE coverage
(
    id            UUID PRIMARY KEY,
    space_id      UUID        NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    kind          TEXT        NOT NULL CHECK (kind IN ('WARRANTY', 'STATUTORY', 'INSURANCE', 'INSPECTION', 'SERVICE')),
    title         TEXT        NOT NULL CHECK (length(title) BETWEEN 1 AND 200),
    item_id       UUID REFERENCES item (id) ON DELETE SET NULL,
    document_id   UUID REFERENCES document (id) ON DELETE SET NULL,
    starts_on     DATE        NOT NULL,
    ends_on       DATE        NOT NULL,
    -- inspections and service come back: marking one done moves both dates by this many months
    repeat_months INTEGER CHECK (repeat_months BETWEEN 1 AND 120),
    provider      TEXT CHECK (length(provider) <= 200),
    notes         TEXT CHECK (length(notes) <= 2000),
    -- RECEIPT: made from the warranty period of a confirmed document, updated when it is confirmed again
    source        TEXT        NOT NULL CHECK (source IN ('MANUAL', 'RECEIPT')),
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL,
    CHECK (ends_on >= starts_on)
);

CREATE INDEX coverage_space ON coverage (space_id, ends_on);
CREATE INDEX coverage_ends ON coverage (ends_on);
CREATE INDEX coverage_item ON coverage (space_id, item_id);
CREATE UNIQUE INDEX coverage_from_receipt ON coverage (document_id, kind) WHERE source = 'RECEIPT';

-- What a person wants to be reminded of, when, and when not.
CREATE TABLE notification_settings
(
    user_id     UUID PRIMARY KEY REFERENCES user_account (id) ON DELETE CASCADE,
    enabled     BOOLEAN     NOT NULL,
    zone        TEXT        NOT NULL,
    remind_at   TIME        NOT NULL,
    days_before INTEGER[]   NOT NULL,
    kinds       TEXT[]      NOT NULL,
    quiet_from  TIME,
    quiet_to    TIME,
    updated_at  TIMESTAMPTZ NOT NULL,
    CHECK ((quiet_from IS NULL) = (quiet_to IS NULL))
);

-- Where reminders go: an Apprise URL (mailto://, tgram://, discord://, gotify://, ntfy://, json://…).
CREATE TABLE notification_channel
(
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    name       TEXT        NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
    url        TEXT        NOT NULL CHECK (length(url) BETWEEN 3 AND 2000),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX notification_channel_user ON notification_channel (user_id);

-- Every reminder due and what happened to it: the log the person sees, and the guard against sending twice.
CREATE TABLE notification_delivery
(
    id          UUID PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    channel_id  UUID REFERENCES notification_channel (id) ON DELETE SET NULL,
    channel     TEXT        NOT NULL,
    space_id    UUID        NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    coverage_id UUID REFERENCES coverage (id) ON DELETE SET NULL,
    title       TEXT        NOT NULL,
    ends_on     DATE        NOT NULL,
    days_before INTEGER     NOT NULL,
    due_at      TIMESTAMPTZ NOT NULL,
    status      TEXT        NOT NULL CHECK (status IN ('SENT', 'FAILED', 'GAVE_UP')),
    attempts    INTEGER     NOT NULL,
    error       TEXT,
    sent_at     TIMESTAMPTZ,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX notification_delivery_once
    ON notification_delivery (user_id, channel_id, coverage_id, ends_on, days_before);
CREATE INDEX notification_delivery_log ON notification_delivery (user_id, updated_at DESC);

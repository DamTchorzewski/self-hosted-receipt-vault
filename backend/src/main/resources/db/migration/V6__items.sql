-- Items and what they cost (ADR 0009). Amounts are in the item's currency; its expenses use the same one.

CREATE TABLE item
(
    id            UUID PRIMARY KEY,
    space_id      UUID           NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    name          TEXT           NOT NULL CHECK (length(name) BETWEEN 1 AND 200),
    category      TEXT           NOT NULL CHECK (category IN
        ('VEHICLE', 'ELECTRONICS', 'APPLIANCE', 'TOOL', 'FURNITURE', 'SPORT', 'OTHER')),
    purchased_on  DATE           NOT NULL,
    price         NUMERIC(14, 2) NOT NULL CHECK (price >= 0),
    currency      TEXT           NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    -- the receipt or invoice of the purchase; kept when the document is deleted
    document_id   UUID REFERENCES document (id) ON DELETE SET NULL,
    serial_number TEXT,
    notes         TEXT,
    depreciation  TEXT           NOT NULL CHECK (depreciation IN ('NONE', 'STRAIGHT_LINE', 'DECLINING_BALANCE')),
    life_months   INTEGER CHECK (life_months BETWEEN 1 AND 600),
    rate_percent  NUMERIC(5, 2) CHECK (rate_percent > 0 AND rate_percent <= 100),
    residual      NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (residual >= 0),
    disposed_on   DATE,
    sale_price    NUMERIC(14, 2) CHECK (sale_price >= 0),
    created_at    TIMESTAMPTZ    NOT NULL,
    updated_at    TIMESTAMPTZ    NOT NULL,
    CHECK (depreciation <> 'STRAIGHT_LINE' OR life_months IS NOT NULL),
    CHECK (depreciation <> 'DECLINING_BALANCE' OR rate_percent IS NOT NULL)
);

CREATE INDEX item_space ON item (space_id, purchased_on DESC);

CREATE TABLE item_expense
(
    id          UUID PRIMARY KEY,
    item_id     UUID           NOT NULL REFERENCES item (id) ON DELETE CASCADE,
    space_id    UUID           NOT NULL REFERENCES space (id) ON DELETE CASCADE,
    spent_on    DATE           NOT NULL,
    category    TEXT           NOT NULL CHECK (category IN
        ('UPGRADE', 'SERVICE', 'PARTS', 'INSURANCE', 'ENERGY', 'OTHER')),
    amount      NUMERIC(14, 2) NOT NULL CHECK (amount >= 0),
    description TEXT           NOT NULL CHECK (length(description) BETWEEN 1 AND 200),
    document_id UUID REFERENCES document (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ    NOT NULL
);

CREATE INDEX item_expense_item ON item_expense (item_id, spent_on DESC);
CREATE INDEX item_expense_document ON item_expense (space_id, document_id);
CREATE INDEX item_document ON item (space_id, document_id);

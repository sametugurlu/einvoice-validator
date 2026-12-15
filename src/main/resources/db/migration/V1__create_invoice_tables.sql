-- Parsed fields are nullable on purpose: an invoice with missing fields is still
-- stored, together with the validation errors that explain what is missing.

CREATE TABLE invoice (
    id             UUID PRIMARY KEY,
    invoice_number TEXT,
    issue_date     DATE,
    seller_tax_id  TEXT,
    buyer_tax_id   TEXT,
    currency       TEXT,
    net_total      NUMERIC,
    vat_total      NUMERIC,
    grand_total    NUMERIC,
    status         VARCHAR(16) NOT NULL,
    raw_xml        TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL
);

-- Not unique: duplicates are stored as INVALID with a DUPLICATE_INVOICE_NUMBER error.
CREATE INDEX idx_invoice_invoice_number ON invoice (invoice_number);
CREATE INDEX idx_invoice_status_created_at ON invoice (status, created_at DESC);

CREATE TABLE invoice_line (
    id          BIGSERIAL PRIMARY KEY,
    invoice_id  UUID    NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    line_number INTEGER NOT NULL,
    description TEXT,
    quantity    NUMERIC,
    unit_price  NUMERIC,
    line_total  NUMERIC,
    vat_rate    NUMERIC,
    vat_amount  NUMERIC
);

CREATE INDEX idx_invoice_line_invoice_id ON invoice_line (invoice_id);

CREATE TABLE validation_error (
    id         BIGSERIAL PRIMARY KEY,
    invoice_id UUID        NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    position   INTEGER     NOT NULL,
    code       VARCHAR(64) NOT NULL,
    field      TEXT,
    message    TEXT        NOT NULL
);

CREATE INDEX idx_validation_error_invoice_id ON validation_error (invoice_id);

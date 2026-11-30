-- Single-tenant billing. Existing company/service data is retained.
CREATE SEQUENCE IF NOT EXISTS company_bill_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS company_bill_line_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS company_bill_payment_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS company_discount_sequence START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS company_bill (
    id BIGINT PRIMARY KEY,
    bill_number VARCHAR(50) NOT NULL UNIQUE,
    request_key UUID NOT NULL UNIQUE,
    request_hash VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL REFERENCES company(id),
    company_name VARCHAR(255) NOT NULL,
    client_name VARCHAR(255),
    pan VARCHAR(255),
    currency VARCHAR(3) NOT NULL DEFAULT 'NPR',
    issue_date DATE NOT NULL,
    due_date DATE,
    standing_discount_type VARCHAR(255),
    standing_discount_value NUMERIC(16,2),
    standing_discount_category VARCHAR(255),
    extra_discount_type VARCHAR(255) NOT NULL,
    extra_discount_value NUMERIC(16,2) NOT NULL DEFAULT 0,
    tax_rate NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (tax_rate BETWEEN 0 AND 100),
    firm_subtotal NUMERIC(16,2) NOT NULL CHECK (firm_subtotal >= 0),
    govt_subtotal NUMERIC(16,2) NOT NULL CHECK (govt_subtotal >= 0),
    standing_discount NUMERIC(16,2) NOT NULL CHECK (standing_discount >= 0),
    extra_discount NUMERIC(16,2) NOT NULL CHECK (extra_discount >= 0),
    taxable_amount NUMERIC(16,2) NOT NULL CHECK (taxable_amount >= 0),
    tax_amount NUMERIC(16,2) NOT NULL CHECK (tax_amount >= 0),
    total NUMERIC(16,2) NOT NULL CHECK (total > 0),
    paid_amount NUMERIC(16,2) NOT NULL DEFAULT 0 CHECK (paid_amount >= 0 AND paid_amount <= total),
    voided BOOLEAN NOT NULL DEFAULT FALSE,
    void_reason VARCHAR(500),
    notes VARCHAR(2000),
    created_by VARCHAR(255), updated_by VARCHAR(255),
    created_at TIMESTAMP, updated_at TIMESTAMP, deleted_at TIMESTAMP,
    CHECK (due_date IS NULL OR due_date >= issue_date),
    CHECK (currency = 'NPR'),
    CHECK (NOT voided OR paid_amount = 0),
    CHECK (standing_discount + extra_discount <= firm_subtotal),
    CHECK (total = taxable_amount + tax_amount + govt_subtotal)
);

CREATE TABLE IF NOT EXISTS company_bill_line (
    id BIGINT PRIMARY KEY,
    bill_id BIGINT NOT NULL REFERENCES company_bill(id),
    service_id BIGINT REFERENCES service(id),
    category_id BIGINT,
    category_name VARCHAR(255),
    description VARCHAR(250) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 10000),
    firm_fee NUMERIC(16,2) NOT NULL CHECK (firm_fee >= 0),
    govt_fee NUMERIC(16,2) NOT NULL CHECK (govt_fee >= 0)
);

CREATE TABLE IF NOT EXISTS company_bill_payment (
    id BIGINT PRIMARY KEY,
    bill_id BIGINT NOT NULL REFERENCES company_bill(id),
    request_key UUID NOT NULL UNIQUE,
    amount NUMERIC(16,2) NOT NULL CHECK (amount > 0),
    paid_on DATE NOT NULL,
    method VARCHAR(255) NOT NULL,
    reference VARCHAR(150), notes VARCHAR(1000),
    created_by VARCHAR(255), updated_by VARCHAR(255),
    created_at TIMESTAMP, updated_at TIMESTAMP, deleted_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS company_discount (
    id BIGINT PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES company(id),
    company_name VARCHAR(255) NOT NULL,
    type VARCHAR(255) NOT NULL CHECK (type IN ('PERCENTAGE','FIXED')),
    value NUMERIC(16,2) NOT NULL CHECK (value > 0 AND (type <> 'PERCENTAGE' OR value <= 100)),
    category_id BIGINT REFERENCES service_category(id),
    category_name VARCHAR(255),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(500),
    created_by VARCHAR(255), updated_by VARCHAR(255),
    created_at TIMESTAMP, updated_at TIMESTAMP, deleted_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_company_bill_company ON company_bill(company_id);
CREATE INDEX IF NOT EXISTS idx_company_bill_issue_date ON company_bill(issue_date);
CREATE INDEX IF NOT EXISTS idx_company_bill_open_due ON company_bill(due_date) WHERE NOT voided AND paid_amount < total;
CREATE INDEX IF NOT EXISTS idx_company_bill_line_bill ON company_bill_line(bill_id);
CREATE INDEX IF NOT EXISTS idx_company_bill_payment_bill ON company_bill_payment(bill_id);

-- Permissions are available in Settings; system administrators already have is_admin.
-- Grant these explicitly to other roles; billing access is not granted to every user.
SELECT setval('permission_category_sequence', greatest((SELECT last_value FROM permission_category_sequence),
    coalesce((SELECT max(id) FROM permission_category),0)+1), false);
SELECT setval('permission_sequence', greatest((SELECT last_value FROM permission_sequence),
    coalesce((SELECT max(id) FROM permission),0)+1), false);
INSERT INTO permission_category (id, name, created_at)
SELECT nextval('permission_category_sequence'), 'Billing', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM permission_category WHERE name = 'Billing');

INSERT INTO permission (id, name, code, permission_type, permission_category, created_at)
SELECT nextval('permission_sequence'), p.name, p.code, p.type, c.id, CURRENT_TIMESTAMP
FROM (VALUES
    ('View company bills', 'view_company_bill', 'VIEW'),
    ('Create company bills', 'add_company_bill', 'CREATE'),
    ('Record payments and void bills', 'update_company_bill', 'UPDATE'),
    ('Manage company discounts', 'manage_company_discount', 'OTHER')
) AS p(name,code,type)
CROSS JOIN permission_category c
WHERE c.name = 'Billing' AND NOT EXISTS (SELECT 1 FROM permission existing WHERE existing.code = p.code);

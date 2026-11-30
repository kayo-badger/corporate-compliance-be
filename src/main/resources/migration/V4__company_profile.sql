-- Company profile extensions
ALTER TABLE company ADD COLUMN IF NOT EXISTS office_phone VARCHAR(255);
ALTER TABLE company ADD COLUMN IF NOT EXISTS whatsapp VARCHAR(255);
ALTER TABLE company ADD COLUMN IF NOT EXISTS email VARCHAR(255);
ALTER TABLE company ADD COLUMN IF NOT EXISTS contact_person VARCHAR(255);
ALTER TABLE company ADD COLUMN IF NOT EXISTS registering_authority VARCHAR(255);
ALTER TABLE company ADD COLUMN IF NOT EXISTS registering_office VARCHAR(255);
ALTER TABLE company ADD COLUMN IF NOT EXISTS registration_date_bs VARCHAR(20);
ALTER TABLE company ADD COLUMN IF NOT EXISTS company_status VARCHAR(20);
ALTER TABLE company ADD COLUMN IF NOT EXISTS last_fy_audited VARCHAR(20);
ALTER TABLE company ADD COLUMN IF NOT EXISTS last_annual_return_filed VARCHAR(20);
ALTER TABLE company ADD COLUMN IF NOT EXISTS paid_up_capital NUMERIC(19,2);
ALTER TABLE company ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'NPR';
ALTER TABLE company ADD COLUMN IF NOT EXISTS turnover_band VARCHAR(50);
ALTER TABLE company ADD COLUMN IF NOT EXISTS employee_band VARCHAR(50);
ALTER TABLE company ADD COLUMN IF NOT EXISTS social_security_registered BOOLEAN;
ALTER TABLE company ADD COLUMN IF NOT EXISTS facebook_page_url VARCHAR(500);
ALTER TABLE company ADD COLUMN IF NOT EXISTS logo_url VARCHAR(500);
ALTER TABLE company ADD COLUMN IF NOT EXISTS brand_colors VARCHAR(500);
ALTER TABLE company ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

-- Sequences for new tables
CREATE SEQUENCE IF NOT EXISTS company_location_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS company_licence_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS company_stakeholder_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS company_note_sequence START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS company_location (
    id BIGINT NOT NULL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    province VARCHAR(50),
    district_id BIGINT,
    municipality_ward VARCHAR(500),
    sector VARCHAR(255),
    is_primary BOOLEAN DEFAULT FALSE,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    deleted_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS company_licence (
    id BIGINT NOT NULL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    number VARCHAR(255) NOT NULL,
    expiry_date_bs VARCHAR(20),
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    deleted_at TIMESTAMP,
    CONSTRAINT uk_company_licence_number UNIQUE (company_id, number)
);

CREATE TABLE IF NOT EXISTS company_stakeholder (
    id BIGINT NOT NULL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    client_id BIGINT NOT NULL,
    role VARCHAR(50) NOT NULL,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    deleted_at TIMESTAMP,
    CONSTRAINT uk_company_stakeholder UNIQUE (company_id, client_id, role)
);

CREATE TABLE IF NOT EXISTS company_note (
    id BIGINT NOT NULL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    author_id BIGINT,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    deleted_at TIMESTAMP
);

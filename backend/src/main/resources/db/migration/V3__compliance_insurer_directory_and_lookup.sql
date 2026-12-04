-- 1. Searchable database of registered motor insurance providers in India
CREATE TABLE insurance_providers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(60) NOT NULL UNIQUE,
    display_name VARCHAR(150) NOT NULL,
    legal_name VARCHAR(200) NOT NULL,
    aliases_text VARCHAR(500),
    irdai_reg_no VARCHAR(30),
    api_lookup_supported BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 100,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_insurance_providers_active_order ON insurance_providers(active, display_order, display_name);

INSERT INTO insurance_providers (code, display_name, legal_name, aliases_text, irdai_reg_no, display_order) VALUES
    ('ICICI_LOMBARD', 'ICICI Lombard', 'ICICI Lombard General Insurance Company Limited', 'ICICI Lombard General Insurance', '115', 1),
    ('HDFC_ERGO', 'HDFC ERGO', 'HDFC ERGO General Insurance Company Limited', 'HDFC ERGO General Insurance, L&T General Insurance', '146', 2),
    ('TATA_AIG', 'Tata AIG', 'Tata AIG General Insurance Company Limited', 'Tata AIG General Insurance', '108', 3),
    ('BAJAJ_GENERAL', 'Bajaj General Insurance', 'Bajaj Allianz General Insurance Company Limited', 'Bajaj Allianz, Bajaj Allianz General Insurance', '113', 4),
    ('SBI_GENERAL', 'SBI General Insurance', 'SBI General Insurance Company Limited', 'SBI General', '144', 5),
    ('NEW_INDIA', 'New India Assurance', 'The New India Assurance Company Limited', 'NIACL, New India Assurance Co', '190', 6),
    ('UNITED_INDIA', 'United India Insurance', 'United India Insurance Company Limited', 'UIIC, United India', '545', 7),
    ('ORIENTAL_INSURANCE', 'Oriental Insurance', 'The Oriental Insurance Company Limited', 'OICL, Oriental Insurance Co', '556', 8),
    ('NATIONAL_INSURANCE', 'National Insurance', 'National Insurance Company Limited', 'NICL, National Insurance Co', '58', 9),
    ('RELIANCE_GENERAL', 'Reliance General Insurance', 'Reliance General Insurance Company Limited', 'RGI, Reliance General', '103', 10),
    ('GO_DIGIT', 'Go Digit General Insurance', 'Go Digit General Insurance Limited', 'Digit Insurance, Go Digit', '158', 11),
    ('ACKO', 'ACKO General Insurance', 'Acko General Insurance Limited', 'Acko Insurance, ACKO', '157', 12),
    ('ROYAL_SUNDARAM', 'Royal Sundaram', 'Royal Sundaram General Insurance Co. Limited', 'Royal Sundaram Alliance', '102', 13),
    ('CHOLAMANDALAM_MS', 'Cholamandalam MS', 'Cholamandalam MS General Insurance Company Limited', 'Chola MS, Cholamandalam', '123', 14),
    ('IFFCO_TOKIO', 'IFFCO Tokio', 'IFFCO Tokio General Insurance Company Limited', 'IFFCO Tokio General Insurance', '106', 15),
    ('ZUNO', 'Zuno General Insurance', 'Zuno General Insurance Limited', 'Edelweiss General Insurance, Zuno', '159', 16),
    ('UNIVERSAL_SOMPO', 'Universal Sompo', 'Universal Sompo General Insurance Company Limited', 'Universal Sompo General Insurance', '134', 17),
    ('KOTAK_ZURICH', 'Zurich Kotak General Insurance', 'Zurich Kotak General Insurance Company (India) Limited', 'Kotak Mahindra General Insurance, Kotak General', '152', 18),
    ('SHRIRAM_GENERAL', 'Shriram General Insurance', 'Shriram General Insurance Company Limited', 'Shriram GI', '137', 19),
    ('LIBERTY_GENERAL', 'Liberty General Insurance', 'Liberty General Insurance Limited', 'Liberty Videocon General Insurance', '150', 20),
    ('MAGMA_HDI', 'Magma HDI General Insurance', 'Magma HDI General Insurance Company Limited', 'Magma HDI', '149', 21);

-- 2. Server-issued short-lived verification receipts so VERIFIED_OFFICIAL cannot be spoofed by clients
CREATE TABLE compliance_verification_receipts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    record_kind VARCHAR(20) NOT NULL CHECK (record_kind IN ('INSURANCE', 'PUC')),
    registration_number VARCHAR(50) NOT NULL,
    identifier_number VARCHAR(100) NOT NULL,
    provider_or_centre VARCHAR(150),
    policy_type_or_result VARCHAR(30) NOT NULL,
    start_or_issue_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    insured_declared_value NUMERIC(14, 2),
    verification_source VARCHAR(100) NOT NULL,
    verified_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_compliance_verification_receipts_vehicle
    ON compliance_verification_receipts(vehicle_id, record_kind, created_at DESC);

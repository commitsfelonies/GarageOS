-- GarageOS Baseline Schema (Vehicle Ownership & Fleet Management)
-- All vehicle specifications are manually configurable initially;
-- compliance records default to USER_ENTERED until a separately approved verification adapter promotes them.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. Identity & Ownership Accounts
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(30),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(150) NOT NULL,
    account_type VARCHAR(30) NOT NULL CHECK (account_type IN ('PERSONAL', 'FAMILY', 'ORGANISATION')),
    currency_code VARCHAR(3) NOT NULL DEFAULT 'INR',
    distance_unit VARCHAR(10) NOT NULL DEFAULT 'KM' CHECK (distance_unit IN ('KM', 'MI')),
    volume_unit VARCHAR(10) NOT NULL DEFAULT 'L' CHECK (volume_unit IN ('L', 'GAL')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE account_memberships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(30) NOT NULL CHECK (role IN ('OWNER', 'CO_OWNER', 'FLEET_ADMIN', 'DRIVER', 'VIEWER')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (account_id, user_id)
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    family_id UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user_family ON refresh_tokens(user_id, family_id);

-- 2. Central Entity: Vehicles & Odometer History
CREATE TABLE vehicles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    vehicle_type VARCHAR(30) NOT NULL CHECK (vehicle_type IN ('CAR', 'MOTORCYCLE', 'SCOOTER', 'EV', 'SUV', 'TRUCK', 'OTHER')),
    nickname VARCHAR(100),
    manufacturer VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    variant VARCHAR(100),
    manufacturing_year INT NOT NULL CHECK (manufacturing_year BETWEEN 1900 AND 2100),
    fuel_type VARCHAR(30) NOT NULL CHECK (fuel_type IN ('PETROL', 'DIESEL', 'CNG', 'ELECTRIC', 'HYBRID', 'OTHER')),
    transmission VARCHAR(30) NOT NULL CHECK (transmission IN ('MANUAL', 'AUTOMATIC', 'AMT', 'CVT', 'DCT', 'EV_SINGLE_SPEED', 'OTHER')),
    registration_number VARCHAR(40) NOT NULL,
    vin VARCHAR(50),
    current_odometer BIGINT NOT NULL DEFAULT 0 CHECK (current_odometer >= 0),
    purchase_date DATE,
    purchase_price NUMERIC(14, 2) CHECK (purchase_price IS NULL OR purchase_price >= 0),
    primary_photo_doc_id UUID,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SOLD', 'ARCHIVED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vehicles_account ON vehicles(account_id, status);
CREATE INDEX idx_vehicles_reg ON vehicles(account_id, registration_number);

-- Fleet-ready vehicle driver assignments (activated in Phase 6)
CREATE TABLE vehicle_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    assigned_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    assigned_from DATE NOT NULL,
    assigned_to DATE,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vehicle_assignments_vehicle ON vehicle_assignments(vehicle_id, assigned_from DESC);

CREATE TABLE odometer_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    reading_value BIGINT NOT NULL CHECK (reading_value >= 0),
    source_type VARCHAR(30) NOT NULL CHECK (source_type IN ('INITIAL', 'MANUAL', 'FUEL', 'MAINTENANCE')),
    source_ref_id UUID,
    recorded_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_odometer_logs_vehicle_time ON odometer_logs(vehicle_id, recorded_at DESC);

-- 3. Private Document Vault (Photos, Invoices, RC, Insurance, PUC)
CREATE TABLE vehicle_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    doc_type VARCHAR(40) NOT NULL CHECK (doc_type IN ('VEHICLE_PHOTO', 'SERVICE_INVOICE', 'INSURANCE_POLICY', 'PUC_CERTIFICATE', 'REGISTRATION_RC', 'EXPENSE_RECEIPT', 'OTHER')),
    storage_key VARCHAR(512) NOT NULL UNIQUE,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0),
    sha256_checksum VARCHAR(64),
    upload_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (upload_status IN ('PENDING', 'ACTIVE', 'DELETED')),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'USER_ENTERED' CHECK (verification_status IN ('USER_ENTERED', 'VERIFIED_OFFICIAL')),
    uploaded_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vehicle_documents_vehicle ON vehicle_documents(vehicle_id, doc_type, upload_status);

ALTER TABLE vehicles
    ADD CONSTRAINT fk_vehicles_primary_photo
    FOREIGN KEY (primary_photo_doc_id) REFERENCES vehicle_documents(id) ON DELETE SET NULL;

-- 4. Fuel Management
CREATE TABLE fuel_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    odometer_reading BIGINT NOT NULL CHECK (odometer_reading >= 0),
    quantity NUMERIC(10, 3) NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(10, 3) NOT NULL CHECK (unit_price >= 0),
    total_amount NUMERIC(12, 2) NOT NULL CHECK (total_amount >= 0),
    is_full_tank BOOLEAN NOT NULL DEFAULT TRUE,
    fuel_grade VARCHAR(40),
    station_name VARCHAR(150),
    calculated_efficiency NUMERIC(10, 3),
    fueled_at TIMESTAMPTZ NOT NULL,
    notes TEXT,
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fuel_logs_vehicle_time ON fuel_logs(vehicle_id, fueled_at DESC);

-- 5. Maintenance & Service History (Owner records only; provider is historical text metadata)
CREATE TABLE maintenance_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    category VARCHAR(40) NOT NULL CHECK (category IN ('OIL_CHANGE', 'TYRES', 'BRAKES', 'BATTERY', 'GENERAL_SERVICE', 'REPAIR', 'INSPECTION', 'OTHER')),
    title VARCHAR(150) NOT NULL,
    description TEXT,
    service_date DATE NOT NULL,
    odometer_at_service BIGINT CHECK (odometer_at_service IS NULL OR odometer_at_service >= 0),
    provider_name VARCHAR(150),
    provider_location VARCHAR(255),
    total_cost NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (total_cost >= 0),
    invoice_doc_id UUID REFERENCES vehicle_documents(id) ON DELETE SET NULL,
    next_due_date DATE,
    next_due_odometer BIGINT CHECK (next_due_odometer IS NULL OR next_due_odometer >= 0),
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_maintenance_records_vehicle_date ON maintenance_records(vehicle_id, service_date DESC);

CREATE TABLE component_health_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    component_type VARCHAR(40) NOT NULL CHECK (component_type IN ('BATTERY', 'TYRE_FL', 'TYRE_FR', 'TYRE_RL', 'TYRE_RR', 'TYRE_FRONT', 'TYRE_REAR', 'BRAKE_PADS', 'OTHER')),
    brand_model VARCHAR(150),
    installed_date DATE,
    installed_odometer BIGINT CHECK (installed_odometer IS NULL OR installed_odometer >= 0),
    condition_status VARCHAR(30) NOT NULL DEFAULT 'GOOD' CHECK (condition_status IN ('GOOD', 'MONITOR', 'REPLACE_SOON', 'CRITICAL')),
    warranty_expiry_date DATE,
    notes TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_component_health_vehicle ON component_health_records(vehicle_id, component_type);

-- 6. Insurance & PUC Compliance (Clear manual vs official verification provenance)
CREATE TABLE insurance_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    insurer_name VARCHAR(150) NOT NULL,
    policy_number VARCHAR(100) NOT NULL,
    policy_type VARCHAR(30) NOT NULL CHECK (policy_type IN ('COMPREHENSIVE', 'THIRD_PARTY', 'OWN_DAMAGE')),
    start_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    premium_amount NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (premium_amount >= 0),
    insured_declared_value NUMERIC(14, 2) CHECK (insured_declared_value IS NULL OR insured_declared_value >= 0),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'USER_ENTERED' CHECK (verification_status IN ('USER_ENTERED', 'VERIFIED_OFFICIAL')),
    verification_source VARCHAR(100),
    verified_at TIMESTAMPTZ,
    policy_doc_id UUID REFERENCES vehicle_documents(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_insurance_vehicle_expiry ON insurance_policies(vehicle_id, expiry_date DESC);

CREATE TABLE puc_certificates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    certificate_number VARCHAR(100) NOT NULL,
    testing_centre_name VARCHAR(150),
    issue_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    emission_result VARCHAR(20) NOT NULL DEFAULT 'PASS' CHECK (emission_result IN ('PASS', 'FAIL')),
    test_cost NUMERIC(10, 2) NOT NULL DEFAULT 0 CHECK (test_cost >= 0),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'USER_ENTERED' CHECK (verification_status IN ('USER_ENTERED', 'VERIFIED_OFFICIAL')),
    verification_source VARCHAR(100),
    verified_at TIMESTAMPTZ,
    certificate_doc_id UUID REFERENCES vehicle_documents(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_puc_vehicle_expiry ON puc_certificates(vehicle_id, expiry_date DESC);

-- 7. Unified Ownership Expense Ledger & Maintenance Reminders
CREATE TABLE expense_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    category VARCHAR(40) NOT NULL CHECK (category IN ('FUEL', 'MAINTENANCE', 'REPAIR', 'INSURANCE', 'PUC', 'TAX', 'TOLL', 'PARKING', 'ACCESSORY', 'OTHER')),
    source_type VARCHAR(30) NOT NULL CHECK (source_type IN ('MANUAL', 'FUEL_LOG', 'MAINTENANCE_RECORD', 'INSURANCE_POLICY', 'PUC_CERTIFICATE')),
    source_ref_id UUID,
    amount NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    incurred_date DATE NOT NULL,
    title VARCHAR(150) NOT NULL,
    notes TEXT,
    receipt_doc_id UUID REFERENCES vehicle_documents(id) ON DELETE SET NULL,
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_expenses_account_date ON expense_entries(account_id, incurred_date DESC);
CREATE INDEX idx_expenses_vehicle_date ON expense_entries(vehicle_id, incurred_date DESC);

CREATE TABLE maintenance_reminders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    reminder_type VARCHAR(40) NOT NULL CHECK (reminder_type IN ('MAINTENANCE', 'INSURANCE_EXPIRY', 'PUC_EXPIRY', 'REGISTRATION_EXPIRY')),
    trigger_mode VARCHAR(20) NOT NULL CHECK (trigger_mode IN ('ODOMETER', 'DATE', 'BOTH')),
    interval_distance BIGINT CHECK (interval_distance IS NULL OR interval_distance > 0),
    interval_days INT CHECK (interval_days IS NULL OR interval_days > 0),
    due_odometer BIGINT CHECK (due_odometer IS NULL OR due_odometer >= 0),
    due_date DATE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DUE', 'SNOOZED', 'COMPLETED', 'DISMISSED')),
    last_notified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_reminders_vehicle_status ON maintenance_reminders(vehicle_id, status);

-- 8. Security Audit Logs, ShedLock & Spring Modulith Event Publication
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID REFERENCES accounts(id) ON DELETE SET NULL,
    actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id UUID,
    action VARCHAR(60) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_account_time ON audit_logs(account_id, created_at DESC);

CREATE TABLE shedlock (
    name VARCHAR(64) NOT NULL PRIMARY KEY,
    lock_until TIMESTAMPTZ NOT NULL,
    locked_at TIMESTAMPTZ NOT NULL,
    locked_by VARCHAR(255) NOT NULL
);

CREATE TABLE event_publication (
    id UUID NOT NULL PRIMARY KEY,
    listener_id TEXT NOT NULL,
    event_type TEXT NOT NULL,
    serialized_event TEXT NOT NULL,
    publication_date TIMESTAMPTZ NOT NULL,
    completion_date TIMESTAMPTZ
);

CREATE INDEX idx_event_publication_completion ON event_publication(completion_date);

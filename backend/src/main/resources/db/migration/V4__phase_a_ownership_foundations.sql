-- Phase A Ownership Foundations Migration

-- 1. Digital Glovebox: Warranty & Purchase Invoices + Expiry / Notes
ALTER TABLE vehicle_documents
    DROP CONSTRAINT IF EXISTS vehicle_documents_doc_type_check;

ALTER TABLE vehicle_documents
    ADD CONSTRAINT vehicle_documents_doc_type_check CHECK (
        doc_type IN (
            'VEHICLE_PHOTO',
            'SERVICE_INVOICE',
            'INSURANCE_POLICY',
            'PUC_CERTIFICATE',
            'REGISTRATION_RC',
            'EXPENSE_RECEIPT',
            'WARRANTY_DOCUMENT',
            'PURCHASE_INVOICE',
            'OTHER'
        )
    );

ALTER TABLE vehicle_documents
    ADD COLUMN expiry_date DATE,
    ADD COLUMN notes VARCHAR(500);

CREATE INDEX idx_vehicle_documents_expiry ON vehicle_documents(vehicle_id, expiry_date);

-- 2. Emergency & Roadside Assistance Information per Vehicle
CREATE TABLE vehicle_emergency_contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL UNIQUE REFERENCES vehicles(id) ON DELETE CASCADE,
    rsa_provider VARCHAR(150),
    rsa_phone VARCHAR(40),
    rsa_membership_number VARCHAR(100),
    insurance_helpline VARCHAR(40),
    towing_contact_name VARCHAR(150),
    towing_phone VARCHAR(40),
    emergency_contact_name VARCHAR(150),
    emergency_contact_phone VARCHAR(40),
    medical_notes TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Odometer Intelligence: Explicit Corrections & Anomaly Detection
ALTER TABLE odometer_logs
    DROP CONSTRAINT IF EXISTS odometer_logs_source_type_check;

ALTER TABLE odometer_logs
    ADD CONSTRAINT odometer_logs_source_type_check CHECK (
        source_type IN ('INITIAL', 'MANUAL', 'FUEL', 'MAINTENANCE', 'CORRECTION')
    );

ALTER TABLE odometer_logs
    ADD COLUMN notes VARCHAR(500),
    ADD COLUMN anomaly_flag BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN anomaly_reason VARCHAR(255);

-- 4. Expanded Component Health Types & Inspection History
ALTER TABLE component_health_records
    DROP CONSTRAINT IF EXISTS component_health_records_component_type_check;

ALTER TABLE component_health_records
    ADD CONSTRAINT component_health_records_component_type_check CHECK (
        component_type IN (
            'BATTERY',
            'TYRE_FL',
            'TYRE_FR',
            'TYRE_RL',
            'TYRE_RR',
            'TYRE_FRONT',
            'TYRE_REAR',
            'BRAKE_PADS',
            'ENGINE_OIL',
            'COOLANT',
            'CLUTCH',
            'TRANSMISSION',
            'SUSPENSION',
            'AIR_CONDITIONING',
            'OTHER'
        )
    );

ALTER TABLE component_health_records
    ADD COLUMN expected_interval_km BIGINT CHECK (expected_interval_km IS NULL OR expected_interval_km > 0),
    ADD COLUMN expected_interval_months INT CHECK (expected_interval_months IS NULL OR expected_interval_months > 0),
    ADD COLUMN replacement_cost NUMERIC(12, 2) CHECK (replacement_cost IS NULL OR replacement_cost >= 0),
    ADD COLUMN last_inspected_date DATE;

CREATE TABLE component_inspection_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    component_id UUID NOT NULL REFERENCES component_health_records(id) ON DELETE CASCADE,
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    inspected_date DATE NOT NULL,
    odometer_at_inspection BIGINT CHECK (odometer_at_inspection IS NULL OR odometer_at_inspection >= 0),
    condition_status VARCHAR(30) NOT NULL CHECK (condition_status IN ('GOOD', 'MONITOR', 'REPLACE_SOON', 'CRITICAL')),
    notes TEXT,
    inspection_cost NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (inspection_cost >= 0),
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_component_inspection_logs_component ON component_inspection_logs(component_id, inspected_date DESC, created_at DESC);

-- 5. Family / Team Invitations & Per-Vehicle Access Overrides
CREATE TABLE account_invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL CHECK (role IN ('OWNER', 'CO_OWNER', 'FLEET_ADMIN', 'DRIVER', 'VIEWER')),
    token VARCHAR(120) NOT NULL UNIQUE,
    invited_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'REVOKED', 'EXPIRED')),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_account_invitations_account ON account_invitations(account_id, status, created_at DESC);
CREATE INDEX idx_account_invitations_email ON account_invitations(LOWER(email), status);

CREATE TABLE vehicle_member_shares (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    access_level VARCHAR(20) NOT NULL CHECK (access_level IN ('NONE', 'READ', 'WRITE', 'ADMIN')),
    granted_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (vehicle_id, user_id)
);

CREATE INDEX idx_vehicle_member_shares_vehicle ON vehicle_member_shares(vehicle_id);

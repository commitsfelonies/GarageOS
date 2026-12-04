-- Phase C External Integrations, DPDP Consent, FASTag Import & Provenance Hardening

-- 1. DPDP Consent Audit Records
CREATE TABLE consent_grants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    vehicle_id UUID REFERENCES vehicles(id) ON DELETE CASCADE,
    consent_type VARCHAR(50) NOT NULL CHECK (
        consent_type IN (
            'FASTAG_CSV_IMPORT',
            'VAHAN_RC_LOOKUP',
            'ECHALLAN_LOOKUP',
            'INSURANCE_LOOKUP',
            'PUC_LOOKUP'
        )
    ),
    purpose VARCHAR(255) NOT NULL,
    source_metadata VARCHAR(255),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_consent_grants_account ON consent_grants(account_id, granted_at DESC);
CREATE INDEX idx_consent_grants_vehicle ON consent_grants(vehicle_id, granted_at DESC);

-- 2. Expense Ledger Provenance & External Deduplication (FASTag CSV Imports)
ALTER TABLE expense_entries
    ADD COLUMN external_txn_id VARCHAR(120),
    ADD COLUMN provenance VARCHAR(30) NOT NULL DEFAULT 'USER_ENTERED'
        CHECK (provenance IN ('USER_ENTERED', 'IMPORTED', 'VERIFIED_OFFICIAL'));

CREATE UNIQUE INDEX idx_expenses_vehicle_external_txn
    ON expense_entries(vehicle_id, external_txn_id)
    WHERE external_txn_id IS NOT NULL;

ALTER TABLE expense_entries
    DROP CONSTRAINT IF EXISTS expense_entries_source_type_check;

ALTER TABLE expense_entries
    ADD CONSTRAINT expense_entries_source_type_check CHECK (
        source_type IN (
            'MANUAL',
            'FUEL_LOG',
            'MAINTENANCE_RECORD',
            'INSURANCE_POLICY',
            'PUC_CERTIFICATE',
            'TRIP_LOG',
            'FASTAG_IMPORT'
        )
    );

-- 3. Support IMPORTED provenance on insurance & PUC compliance records
ALTER TABLE insurance_policies
    DROP CONSTRAINT IF EXISTS insurance_policies_verification_status_check;

ALTER TABLE insurance_policies
    ADD CONSTRAINT insurance_policies_verification_status_check CHECK (
        verification_status IN ('USER_ENTERED', 'IMPORTED', 'VERIFIED_OFFICIAL')
    );

ALTER TABLE puc_certificates
    DROP CONSTRAINT IF EXISTS puc_certificates_verification_status_check;

ALTER TABLE puc_certificates
    ADD CONSTRAINT puc_certificates_verification_status_check CHECK (
        verification_status IN ('USER_ENTERED', 'IMPORTED', 'VERIFIED_OFFICIAL')
    );

-- 4. Allow safe account erasure cascade when a user assigned as a driver deletes their account
ALTER TABLE vehicle_assignments
    DROP CONSTRAINT IF EXISTS vehicle_assignments_assigned_user_id_fkey;

ALTER TABLE vehicle_assignments
    ADD CONSTRAINT vehicle_assignments_assigned_user_id_fkey
        FOREIGN KEY (assigned_user_id) REFERENCES users(id) ON DELETE CASCADE;

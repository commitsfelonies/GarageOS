-- Phase B Financial Intelligence, Vehicle Valuations & Trip Logging

-- 1. Vehicle Valuations & Depreciation History
CREATE TABLE vehicle_valuations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    valuation_date DATE NOT NULL,
    estimated_value NUMERIC(14, 2) NOT NULL CHECK (estimated_value >= 0),
    valuation_source VARCHAR(30) NOT NULL DEFAULT 'USER_ESTIMATED'
        CHECK (valuation_source IN ('USER_ESTIMATED', 'IMPORTED', 'VERIFIED_MARKET')),
    provider_name VARCHAR(150),
    notes VARCHAR(500),
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vehicle_valuations_vehicle_date
    ON vehicle_valuations(vehicle_id, valuation_date DESC, created_at DESC);

-- 2. Trip Logging
CREATE TABLE vehicle_trips (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    driver_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    purpose VARCHAR(30) NOT NULL DEFAULT 'PERSONAL'
        CHECK (purpose IN ('PERSONAL', 'BUSINESS', 'COMMUTE', 'HIGHWAY_TOUR', 'DELIVERY', 'OTHER')),
    origin VARCHAR(150) NOT NULL,
    destination VARCHAR(150) NOT NULL,
    trip_date DATE NOT NULL,
    start_odometer BIGINT NOT NULL CHECK (start_odometer >= 0),
    end_odometer BIGINT CHECK (end_odometer IS NULL OR end_odometer >= start_odometer),
    distance_km BIGINT NOT NULL DEFAULT 0 CHECK (distance_km >= 0),
    fuel_cost NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (fuel_cost >= 0),
    other_trip_expense NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (other_trip_expense >= 0),
    record_other_expense_in_ledger BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vehicle_trips_vehicle_date ON vehicle_trips(vehicle_id, trip_date DESC, created_at DESC);
CREATE INDEX idx_vehicle_trips_account_date ON vehicle_trips(account_id, trip_date DESC);

-- 3. Extend odometer & expense source enums for Trip integration (deduplicated)
ALTER TABLE odometer_logs
    DROP CONSTRAINT IF EXISTS odometer_logs_source_type_check;

ALTER TABLE odometer_logs
    ADD CONSTRAINT odometer_logs_source_type_check CHECK (
        source_type IN ('INITIAL', 'MANUAL', 'FUEL', 'MAINTENANCE', 'CORRECTION', 'TRIP')
    );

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
            'TRIP_LOG'
        )
    );

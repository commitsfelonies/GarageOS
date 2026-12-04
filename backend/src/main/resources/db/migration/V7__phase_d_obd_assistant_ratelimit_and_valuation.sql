-- Phase D: OBD-II Telemetry, AI Maintenance Assistant & Distributed Rate Limiting

-- 1. OBD-II Telemetry & DTC Snapshots
CREATE TABLE obd_telemetry_snapshots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    source_adapter VARCHAR(30) NOT NULL DEFAULT 'ELM327_BLE'
        CHECK (source_adapter IN ('ELM327_BLE', 'ELM327_WIFI', 'MANUAL_SCANNER', 'COMPANION_IMPORT')),
    captured_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    rpm INT CHECK (rpm IS NULL OR rpm >= 0),
    coolant_temp_c INT,
    battery_voltage NUMERIC(5, 2) CHECK (battery_voltage IS NULL OR battery_voltage >= 0),
    engine_load_pct INT CHECK (engine_load_pct IS NULL OR (engine_load_pct BETWEEN 0 AND 100)),
    speed_kmh INT CHECK (speed_kmh IS NULL OR speed_kmh >= 0),
    odometer_km BIGINT CHECK (odometer_km IS NULL OR odometer_km >= 0),
    dtc_codes_json TEXT,
    notes VARCHAR(1000),
    created_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_obd_telemetry_vehicle_time
    ON obd_telemetry_snapshots(vehicle_id, captured_at DESC);

-- 2. AI Maintenance Assistant Consultations
CREATE TABLE assistant_consultations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    symptom_query TEXT NOT NULL,
    response_summary TEXT NOT NULL,
    possible_causes_json TEXT NOT NULL,
    recommended_checks_json TEXT NOT NULL,
    urgency VARCHAR(20) NOT NULL CHECK (urgency IN ('LOW', 'MODERATE', 'URGENT')),
    provider_mode VARCHAR(30) NOT NULL CHECK (provider_mode IN ('CONFIGURED_LLM', 'RULE_BASED_HEURISTIC')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_assistant_consultations_vehicle_time
    ON assistant_consultations(vehicle_id, created_at DESC);

-- 3. Distributed PostgreSQL-backed Fixed-Window Rate Limit Store
CREATE TABLE rate_limit_buckets (
    bucket_key VARCHAR(160) PRIMARY KEY,
    window_epoch_minute BIGINT NOT NULL,
    request_count INT NOT NULL DEFAULT 1
);

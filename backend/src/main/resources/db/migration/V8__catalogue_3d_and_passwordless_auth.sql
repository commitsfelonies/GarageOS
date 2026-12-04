-- V8: Vehicle Catalogue (19+ OEMs), 3D Asset Registry, Mobile OTP & WebAuthn Passkeys

-- 1. Passwordless-ready Users Extensions
ALTER TABLE users
    ALTER COLUMN password_hash DROP NOT NULL;

ALTER TABLE users
    ADD COLUMN phone_e164 VARCHAR(20),
    ADD COLUMN phone_verified_at TIMESTAMPTZ,
    ADD COLUMN email_verified_at TIMESTAMPTZ;

CREATE UNIQUE INDEX uq_users_phone_e164
    ON users(phone_e164)
    WHERE phone_e164 IS NOT NULL;

UPDATE users
SET email_verified_at = created_at
WHERE email_verified_at IS NULL;

-- 2. Mobile OTP & Separate Email Verification Challenges
CREATE TABLE mobile_otp_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone_hash VARCHAR(64) NOT NULL,
    otp_hash VARCHAR(128) NOT NULL,
    purpose VARCHAR(30) NOT NULL CHECK (purpose IN ('LOGIN', 'LINK_PHONE', 'RECOVERY_VERIFY')),
    expires_at TIMESTAMPTZ NOT NULL,
    resend_available_at TIMESTAMPTZ NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    max_attempts INT NOT NULL DEFAULT 5 CHECK (max_attempts >= 1),
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_mobile_otp_phone_time
    ON mobile_otp_challenges(phone_hash, created_at DESC);

CREATE TABLE email_verification_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    token_hash VARCHAR(128) NOT NULL,
    purpose VARCHAR(30) NOT NULL CHECK (purpose IN ('MOBILE_REGISTRATION', 'ACCOUNT_RECOVERY', 'VERIFY_EMAIL')),
    phone_e164 VARCHAR(20),
    expires_at TIMESTAMPTZ NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    max_attempts INT NOT NULL DEFAULT 5 CHECK (max_attempts >= 1),
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_email_verify_lookup
    ON email_verification_tokens(LOWER(email), purpose, created_at DESC);

-- 3. WebAuthn / FIDO2 Passkey Credentials & Challenges
CREATE TABLE webauthn_credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    credential_id VARCHAR(512) NOT NULL UNIQUE,
    public_key_cose TEXT NOT NULL,
    sign_count BIGINT NOT NULL DEFAULT 0 CHECK (sign_count >= 0),
    aaguid VARCHAR(64),
    transports_json VARCHAR(255),
    label VARCHAR(120) NOT NULL DEFAULT 'Device Passkey',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_used_at TIMESTAMPTZ
);

CREATE INDEX idx_webauthn_credentials_user
    ON webauthn_credentials(user_id, created_at DESC);

CREATE TABLE webauthn_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    challenge VARCHAR(255) NOT NULL UNIQUE,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    ceremony_type VARCHAR(20) NOT NULL CHECK (ceremony_type IN ('REGISTRATION', 'AUTHENTICATION')),
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. Indian Automotive Catalogue & 3D Asset Registry (Assets stored in S3/CDN, never PostgreSQL)
CREATE TABLE vehicle_catalogue_models (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    manufacturer VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    generation VARCHAR(100) NOT NULL,
    year_from INT NOT NULL CHECK (year_from BETWEEN 1950 AND 2100),
    year_to INT CHECK (year_to IS NULL OR year_to >= year_from),
    variants_json TEXT NOT NULL,
    body_style VARCHAR(30) NOT NULL CHECK (
        body_style IN ('SUV', 'SEDAN', 'HATCHBACK', 'MPV', 'PICKUP', 'COUPE', 'CONVERTIBLE', 'MOTORCYCLE', 'SCOOTER', 'OTHER')
    ),
    vehicle_type VARCHAR(30) NOT NULL CHECK (
        vehicle_type IN ('CAR', 'MOTORCYCLE', 'SCOOTER', 'EV', 'SUV', 'TRUCK', 'OTHER')
    ),
    fuel_types_json TEXT NOT NULL,
    transmissions_json TEXT NOT NULL,
    engine_specs VARCHAR(255),
    exterior_colors_json TEXT NOT NULL,
    market_availability VARCHAR(60) NOT NULL DEFAULT 'INDIA_AVAILABLE',
    photo_url VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_catalogue_oem_model_gen
    ON vehicle_catalogue_models(LOWER(manufacturer), LOWER(model), LOWER(generation));

CREATE TABLE vehicle_3d_assets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    catalogue_model_id UUID NOT NULL REFERENCES vehicle_catalogue_models(id) ON DELETE CASCADE,
    generation VARCHAR(100) NOT NULL,
    model_year_compatibility VARCHAR(50),
    asset_location VARCHAR(500),
    file_format VARCHAR(20) NOT NULL DEFAULT 'GLB',
    compression_codec VARCHAR(30) DEFAULT 'DRACO',
    license_type VARCHAR(60) NOT NULL DEFAULT 'PENDING_LICENSE',
    license_info VARCHAR(500),
    availability_status VARCHAR(30) NOT NULL DEFAULT 'MISSING'
        CHECK (availability_status IN ('EXACT_MODEL', 'GENERATION_MATCH', 'BODY_STYLE_FALLBACK', 'MISSING')),
    quality_status VARCHAR(30) NOT NULL DEFAULT 'UNAVAILABLE'
        CHECK (quality_status IN ('PRODUCTION_READY', 'DRAFT', 'UNAVAILABLE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vehicle_3d_assets_model
    ON vehicle_3d_assets(catalogue_model_id);

CREATE TABLE missing_3d_model_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    manufacturer VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    generation VARCHAR(100) NOT NULL DEFAULT '',
    body_style VARCHAR(30) NOT NULL DEFAULT 'OTHER',
    request_count INT NOT NULL DEFAULT 1,
    last_requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_missing_3d_request
    ON missing_3d_model_requests(LOWER(manufacturer), LOWER(model), LOWER(generation));

-- 5. Link Vehicles with Catalogue Generation, Body Style, Colour & Parsed RTO Prefix
ALTER TABLE vehicles
    ADD COLUMN catalogue_model_id UUID REFERENCES vehicle_catalogue_models(id) ON DELETE SET NULL,
    ADD COLUMN generation VARCHAR(100),
    ADD COLUMN body_style VARCHAR(30),
    ADD COLUMN exterior_color VARCHAR(50),
    ADD COLUMN rto_state VARCHAR(80),
    ADD COLUMN rto_office VARCHAR(150);

-- 6. Seed Curated Indian Vehicle Catalogue (19 Major Manufacturers + Popular Generations)
INSERT INTO vehicle_catalogue_models (
    manufacturer, model, generation, year_from, year_to,
    variants_json, body_style, vehicle_type, fuel_types_json, transmissions_json,
    engine_specs, exterior_colors_json, market_availability, photo_url
) VALUES
    ('Tata Motors', 'Nexon', '2nd Gen Facelift (2023-Present)', 2023, NULL,
     '["Smart","Pure","Creative","Fearless","Fearless+ S"]', 'SUV', 'SUV',
     '["PETROL","DIESEL","CNG"]', '["MANUAL","AMT","DCT"]',
     '1.2L Revotron Turbo Petrol / 1.5L Kryojet Diesel', '["Daytona Grey","Calgary White","Pristine White","Fearless Purple","Flame Red","Ocean Blue"]', 'INDIA_AVAILABLE', NULL),
    ('Tata Motors', 'Nexon.ev', '2nd Gen LR/MR (2023-Present)', 2023, NULL,
     '["Creative+ MR","Fearless MR","Empowered LR","Empowered+ LR"]', 'SUV', 'EV',
     '["ELECTRIC"]', '["EV_SINGLE_SPEED"]',
     '30 kWh / 40.5 kWh / 45 kWh Ziptron HV Battery', '["Pristine White","Empowered Oxide","Intensi-Teal","Flame Red"]', 'INDIA_AVAILABLE', NULL),
    ('Tata Motors', 'Punch', '1st Gen (2021-Present)', 2021, NULL,
     '["Pure","Adventure","Accomplished","Creative"]', 'SUV', 'CAR',
     '["PETROL","CNG"]', '["MANUAL","AMT"]',
     '1.2L 3-Cyl Revotron Petrol / Twin-Cylinder iCNG', '["Tornado Blue","Tropical Mist","Daytona Grey","Orcus White"]', 'INDIA_AVAILABLE', NULL),
    ('Tata Motors', 'Harrier', 'Facelift (2023-Present)', 2023, NULL,
     '["Smart","Pure","Adventure","Fearless+ Dark"]', 'SUV', 'SUV',
     '["DIESEL"]', '["MANUAL","AUTOMATIC"]',
     '2.0L Kryotec Turbo Diesel (170 PS)', '["Sunlit Yellow","Coral Red","Pebble Grey","Oberon Black"]', 'INDIA_AVAILABLE', NULL),
    ('Mahindra', 'XUV700', '1st Gen (2021-Present)', 2021, NULL,
     '["MX","AX3","AX5","AX7","AX7 Luxury"]', 'SUV', 'SUV',
     '["PETROL","DIESEL"]', '["MANUAL","AUTOMATIC"]',
     '2.0L mStallion Turbo Petrol / 2.2L mHawk Diesel', '["Everest White","Midnight Black","Dazzling Silver","Napoli Black","Electric Blue"]', 'INDIA_AVAILABLE', NULL),
    ('Mahindra', 'Scorpio-N', '1st Gen (2022-Present)', 2022, NULL,
     '["Z2","Z4","Z6","Z8","Z8L 4XPLOR"]', 'SUV', 'SUV',
     '["PETROL","DIESEL"]', '["MANUAL","AUTOMATIC"]',
     '2.0L mStallion Petrol / 2.2L mHawk Diesel', '["Deep Forest","Dazzling Silver","Napoli Black","Everest White"]', 'INDIA_AVAILABLE', NULL),
    ('Mahindra', 'Thar ROXX', '5-Door (2024-Present)', 2024, NULL,
     '["MX1","MX3","AX3L","AX5L","AX7L 4WD"]', 'SUV', 'SUV',
     '["PETROL","DIESEL"]', '["MANUAL","AUTOMATIC"]',
     '2.0L Turbo Petrol / 2.2L mHawk Diesel', '["Stealth Black","Tango Red","Battleship Grey","Everest White"]', 'INDIA_AVAILABLE', NULL),
    ('Maruti Suzuki', 'Swift', '4th Gen (2024-Present)', 2024, NULL,
     '["LXi","VXi","VXi(O)","ZXi","ZXi+"]', 'HATCHBACK', 'CAR',
     '["PETROL","CNG"]', '["MANUAL","AMT"]',
     '1.2L Z12E 3-Cyl DualJet Petrol', '["Sizzling Red","Pearl Arctic White","Magma Grey","Novel Orange","Luster Blue"]', 'INDIA_AVAILABLE', NULL),
    ('Maruti Suzuki', 'Baleno', '2nd Gen (2022-Present)', 2022, NULL,
     '["Sigma","Delta","Zeta","Alpha"]', 'HATCHBACK', 'CAR',
     '["PETROL","CNG"]', '["MANUAL","AMT"]',
     '1.2L K12N DualJet Petrol', '["Nexa Blue","Opulent Red","Grandeur Grey","Arctic White"]', 'INDIA_AVAILABLE', NULL),
    ('Maruti Suzuki', 'Brezza', '2nd Gen (2022-Present)', 2022, NULL,
     '["LXi","VXi","ZXi","ZXi+"]', 'SUV', 'SUV',
     '["PETROL","CNG"]', '["MANUAL","AUTOMATIC"]',
     '1.5L K15C Smart Hybrid Petrol', '["Sizzling Red","Brave Khaki","Exuberant Blue","Pearl Arctic White"]', 'INDIA_AVAILABLE', NULL),
    ('Hyundai', 'Creta', '2nd Gen Facelift (2024-Present)', 2024, NULL,
     '["E","EX","S","S(O)","SX","SX Tech","SX(O)"]', 'SUV', 'SUV',
     '["PETROL","DIESEL"]', '["MANUAL","CVT","DCT","AUTOMATIC"]',
     '1.5L MPi Petrol / 1.5L Turbo GDi / 1.5L CRDi Diesel', '["Robust Emerald Pearl","Atlas White","Titan Grey","Abyss Black","Fiery Red"]', 'INDIA_AVAILABLE', NULL),
    ('Hyundai', 'i20', '3rd Gen Facelift (2023-Present)', 2023, NULL,
     '["Era","Magna","Sportz","Asta","Asta(O)"]', 'HATCHBACK', 'CAR',
     '["PETROL"]', '["MANUAL","CVT"]',
     '1.2L Kappa Petrol', '["Atlas White","Starry Night","Fiery Red","Titan Grey"]', 'INDIA_AVAILABLE', NULL),
    ('Kia', 'Seltos', '1st Gen Facelift (2023-Present)', 2023, NULL,
     '["HTE","HTK","HTK+","HTX","GTX+","X-Line"]', 'SUV', 'SUV',
     '["PETROL","DIESEL"]', '["MANUAL","CVT","DCT","AUTOMATIC"]',
     '1.5L NA Petrol / 1.5L T-GDi / 1.5L CRDi VGT', '["Pewter Olive","Glacier White Pearl","Aurora Black Pearl","Imperial Blue"]', 'INDIA_AVAILABLE', NULL),
    ('Kia', 'Carens', '1st Gen (2022-Present)', 2022, NULL,
     '["Premium","Prestige","Prestige+","Luxury","Luxury+"]', 'MPV', 'CAR',
     '["PETROL","DIESEL"]', '["MANUAL","DCT","AUTOMATIC"]',
     '1.5L Petrol / 1.5L Turbo / 1.5L CRDi Diesel', '["Imperial Blue","Moss Brown","Glacier White Pearl","Gravity Grey"]', 'INDIA_AVAILABLE', NULL),
    ('Toyota', 'Innova Hycross', '3rd Gen (2022-Present)', 2022, NULL,
     '["GX","GX(O)","VX","ZX","ZX(O) Hybrid"]', 'MPV', 'SUV',
     '["HYBRID","PETROL"]', '["CVT","AUTOMATIC"]',
     '2.0L TNGA Atkinson Strong Hybrid / Petrol', '["Blackish Ageha","Super White","Silver Metallic","Attitude Black"]', 'INDIA_AVAILABLE', NULL),
    ('Toyota', 'Fortuner', '2nd Gen Facelift (2021-Present)', 2021, NULL,
     '["4x2 MT","4x2 AT","4x4 MT","4x4 AT","Legender"]', 'SUV', 'SUV',
     '["DIESEL","PETROL"]', '["MANUAL","AUTOMATIC"]',
     '2.8L 1GD-FTV Turbo Diesel (204 PS)', '["Platinum White Pearl","Attitude Black","Sparkling Black","Silver Metallic"]', 'INDIA_AVAILABLE', NULL),
    ('Honda', 'City', '5th Gen Facelift (2023-Present)', 2023, NULL,
     '["SV","V","VX","ZX","e:HEV ZX"]', 'SEDAN', 'CAR',
     '["PETROL","HYBRID"]', '["MANUAL","CVT"]',
     '1.5L i-VTEC DOHC Petrol / e:HEV Hybrid', '["Platinum White Pearl","Obsidian Blue","Radiant Red","Lunar Silver"]', 'INDIA_AVAILABLE', NULL),
    ('Honda', 'Elevate', '1st Gen (2023-Present)', 2023, NULL,
     '["SV","V","VX","ZX","Apex Edition"]', 'SUV', 'SUV',
     '["PETROL"]', '["MANUAL","CVT"]',
     '1.5L i-VTEC DOHC Petrol', '["Phoenix Orange","Platinum White Pearl","Golden Brown","Meteoroid Grey"]', 'INDIA_AVAILABLE', NULL),
    ('Volkswagen', 'Virtus', 'MQB-A0-IN (2022-Present)', 2022, NULL,
     '["Comfortline","Highline","Topline","GT Plus Sport"]', 'SEDAN', 'CAR',
     '["PETROL"]', '["MANUAL","AUTOMATIC","DCT"]',
     '1.0L TSI (115 PS) / 1.5L TSI EVO (150 PS)', '["Lava Blue","Wild Cherry Red","Candy White","Carbon Steel Grey"]', 'INDIA_AVAILABLE', NULL),
    ('Skoda', 'Kushaq', 'MQB-A0-IN (2021-Present)', 2021, NULL,
     '["Classic","Signature","Sportline","Prestige","Monte Carlo"]', 'SUV', 'SUV',
     '["PETROL"]', '["MANUAL","AUTOMATIC","DCT"]',
     '1.0L TSI / 1.5L TSI EVO ACT', '["Tornado Red","Candy White","Brilliant Silver","Carbon Steel"]', 'INDIA_AVAILABLE', NULL),
    ('Renault', 'Kiger', '1st Gen (2021-Present)', 2021, NULL,
     '["RXE","RXL","RXT(O)","RXZ"]', 'SUV', 'CAR',
     '["PETROL"]', '["MANUAL","AMT","CVT"]',
     '1.0L Energy / 1.0L Turbo Petrol', '["Caspian Blue","Ice Cool White","Moonlight Silver","Radiant Red"]', 'INDIA_AVAILABLE', NULL),
    ('Nissan', 'Magnite', '1st Gen Facelift (2024-Present)', 2024, NULL,
     '["Visia","Acenta","N-Connecta","Tekna","Tekna+"]', 'SUV', 'CAR',
     '["PETROL"]', '["MANUAL","AMT","CVT"]',
     '1.0L B4D NA / 1.0L HRA0 Turbo Petrol', '["Sunrise Copper Orange","Blade Silver","Storm White","Onyx Black"]', 'INDIA_AVAILABLE', NULL),
    ('MG Motor', 'Hector', 'Facelift (2023-Present)', 2023, NULL,
     '["Style","Shine Pro","Select Pro","Smart Pro","Savvy Pro"]', 'SUV', 'SUV',
     '["PETROL","DIESEL"]', '["MANUAL","CVT"]',
     '1.5L Turbo Petrol / 2.0L Multijet Diesel', '["Dune Brown","Glaze Red","Candy White","Starry Black"]', 'INDIA_AVAILABLE', NULL),
    ('BYD', 'Atto 3', '1st Gen (2022-Present)', 2022, NULL,
     '["Dynamic 49.9kWh","Premium 60.5kWh","Superior 60.5kWh"]', 'SUV', 'EV',
     '["ELECTRIC"]', '["EV_SINGLE_SPEED"]',
     '49.92 / 60.48 kWh Blade LFP Battery (150 kW)', '["Ski White","Boulder Grey","Surf Blue","Cosmos Black"]', 'INDIA_AVAILABLE', NULL),
    ('Mercedes-Benz', 'E-Class LWB', 'W214 (2024-Present)', 2024, NULL,
     '["E 200","E 220d","E 450 4MATIC"]', 'SEDAN', 'CAR',
     '["PETROL","DIESEL","HYBRID"]', '["AUTOMATIC"]',
     '2.0L M254 / OM654 / 3.0L I6 ISG Mild Hybrid', '["Obsidian Black","Polar White","High-Tech Silver","Nautic Blue"]', 'INDIA_AVAILABLE', NULL),
    ('BMW', '3 Series Gran Limousine', 'G28 LCI (2023-Present)', 2023, NULL,
     '["330Li M Sport","320Ld M Sport"]', 'SEDAN', 'CAR',
     '["PETROL","DIESEL"]', '["AUTOMATIC"]',
     '2.0L B48 TwinPower Petrol / B47 Diesel', '["Mineral White","Skyscraper Grey","Carbon Black","Portimao Blue"]', 'INDIA_AVAILABLE', NULL),
    ('Audi', 'Q3', '2nd Gen (2022-Present)', 2022, NULL,
     '["Bold Edition","Premium Plus","Technology"]', 'SUV', 'SUV',
     '["PETROL"]', '["DCT"]',
     '2.0L TFSI quattro (190 PS)', '["Navarra Blue","Glacier White","Mythos Black","Pulse Orange"]', 'INDIA_AVAILABLE', NULL),
    ('Volvo', 'XC60', '2nd Gen B5 (2022-Present)', 2022, NULL,
     '["B5 Ultimate Mild-Hybrid AWD"]', 'SUV', 'SUV',
     '["HYBRID","PETROL"]', '["AUTOMATIC"]',
     '2.0L Drive-E 48V Mild Hybrid (250 PS)', '["Crystal White","Onyx Black","Denim Blue","Silver Dawn"]', 'INDIA_AVAILABLE', NULL),
    ('Jeep', 'Compass', 'Facelift (2021-Present)', 2021, NULL,
     '["Sport","Longitude","Limited","Model S","Black Shark"]', 'SUV', 'SUV',
     '["DIESEL"]', '["MANUAL","AUTOMATIC"]',
     '2.0L Multijet II Diesel (170 PS)', '["Techno Metallic Green","Pearl White","Brilliant Black","Galaxy Blue"]', 'INDIA_AVAILABLE', NULL),
    ('Citroën', 'Basalt', '1st Gen (2024-Present)', 2024, NULL,
     '["You","Plus","Max Turbo"]', 'COUPE', 'SUV',
     '["PETROL"]', '["MANUAL","AUTOMATIC"]',
     '1.2L PureTech NA / 1.2L PureTech 110 Turbo', '["Garnet Red","Polar White","Cosmo Blue","Platinum Grey"]', 'INDIA_AVAILABLE', NULL);

-- Register explicit initial fallback status entries in vehicle_3d_assets (never misrepresenting missing models)
INSERT INTO vehicle_3d_assets (
    catalogue_model_id, generation, model_year_compatibility, asset_location,
    file_format, compression_codec, license_type, license_info, availability_status, quality_status
)
SELECT id,
       generation,
       CAST(year_from AS TEXT) || '-Present',
       NULL,
       'GLB',
       'DRACO',
       'PENDING_OEM_OR_COMMERCIAL_LICENSE',
       'No OEM/commercial GLB uploaded yet — falls back cleanly to Vehicle Photograph and labeled Body-Style 3D Silhouette.',
       'MISSING',
       'UNAVAILABLE'
FROM vehicle_catalogue_models;

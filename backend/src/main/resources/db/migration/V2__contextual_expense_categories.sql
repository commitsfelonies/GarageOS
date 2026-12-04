-- Phase 6+ Enhancement: Contextual Expense Categories, Payment Method & Metadata

ALTER TABLE expense_entries
    DROP CONSTRAINT IF EXISTS expense_entries_category_check;

ALTER TABLE expense_entries
    ADD COLUMN IF NOT EXISTS expense_subtype VARCHAR(60),
    ADD COLUMN IF NOT EXISTS payment_method VARCHAR(30),
    ADD COLUMN IF NOT EXISTS metadata_json TEXT;

UPDATE expense_entries
SET expense_subtype = CASE category
    WHEN 'FUEL' THEN 'FUEL'
    WHEN 'MAINTENANCE' THEN 'GENERAL_MAINTENANCE'
    WHEN 'REPAIR' THEN 'LOCAL_MECHANIC_REPAIR'
    WHEN 'INSURANCE' THEN 'INSURANCE_PREMIUM'
    WHEN 'PUC' THEN 'PUC_CERTIFICATE'
    WHEN 'TAX' THEN 'ROAD_TAX_REGISTRATION'
    WHEN 'TOLL' THEN 'FASTAG_TOLL'
    WHEN 'PARKING' THEN 'PARKING'
    WHEN 'ACCESSORY' THEN 'ACCESSORIES'
    ELSE 'CUSTOM'
END
WHERE expense_subtype IS NULL;

ALTER TABLE expense_entries
    ALTER COLUMN expense_subtype SET DEFAULT 'CUSTOM';

ALTER TABLE expense_entries
    ADD CONSTRAINT expense_entries_category_check
    CHECK (category IN (
        'FUEL', 'MAINTENANCE', 'REPAIR', 'INSURANCE', 'PUC',
        'TAX', 'TOLL', 'PARKING', 'ACCESSORY', 'TOWING',
        'WASHING', 'PARTS', 'ROADSIDE_ASSISTANCE', 'FINES', 'OTHER'
    ));

ALTER TABLE expense_entries
    ADD CONSTRAINT expense_entries_payment_method_check
    CHECK (payment_method IS NULL OR payment_method IN (
        'UPI', 'CARD', 'CASH', 'FASTAG', 'NET_BANKING', 'WALLET', 'OTHER'
    ));

CREATE INDEX IF NOT EXISTS idx_expenses_subtype ON expense_entries(vehicle_id, expense_subtype);

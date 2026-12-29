-- Customer and vehicle rows are now shared by many invoices, so each invoice keeps its own
-- copy of the details it was saved with. Editing a customer or vehicle leaves old invoices alone.
ALTER TABLE invoice
    ADD COLUMN customer_name    VARCHAR(200),
    ADD COLUMN customer_phone   VARCHAR(30),
    ADD COLUMN customer_email   VARCHAR(254),
    ADD COLUMN customer_address VARCHAR(300),
    ADD COLUMN vehicle_year     INTEGER,
    ADD COLUMN vehicle_make     VARCHAR(50),
    ADD COLUMN vehicle_model    VARCHAR(50),
    ADD COLUMN vehicle_trim     VARCHAR(50),
    ADD COLUMN vehicle_plate    VARCHAR(15),
    ADD COLUMN vehicle_vin      VARCHAR(17);

UPDATE invoice
SET customer_name    = customer.name,
    customer_phone   = customer.phone,
    customer_email   = customer.email,
    customer_address = customer.address
FROM customer
WHERE customer.id = invoice.customer_id;

UPDATE invoice
SET vehicle_year  = vehicle.model_year,
    vehicle_make  = vehicle.make,
    vehicle_model = vehicle.model,
    vehicle_trim  = vehicle.trim_level,
    vehicle_plate = vehicle.plate,
    vehicle_vin   = vehicle.vin
FROM vehicle
WHERE vehicle.id = invoice.vehicle_id;

ALTER TABLE invoice
    ALTER COLUMN customer_name SET NOT NULL,
    ADD CONSTRAINT ck_invoice_customer_name_not_blank CHECK (btrim(customer_name) <> ''),
    ADD CONSTRAINT ck_invoice_vehicle_vin_length CHECK (vehicle_vin IS NULL OR char_length(vehicle_vin) = 17);

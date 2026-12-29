#!/usr/bin/env bash
# Fills the local dev database with sample shop settings, customers, vehicles and invoices. Usage:
#   ./seed.sh           add the sample data; refuses if the database already has customers
#   ./seed.sh --reset   delete ALL customers, vehicles and invoices first, then add the sample data
# Run the app once first (./start.sh) so Flyway has created the tables.
set -euo pipefail
cd "$(dirname "$0")"

reset=false
case "${1:-}" in
	"") ;;
	--reset) reset=true ;;
	-h | --help)
		sed -n '2,5p' "$0" | sed 's/^# \{0,1\}//'
		exit 0
		;;
	*)
		echo "Unknown option: $1 (try ./seed.sh --help)"
		exit 1
		;;
esac

docker compose up -d --wait postgres >/dev/null

psql() {
	docker compose exec -T postgres psql -U autotech -d autotech -v ON_ERROR_STOP=1 -q "$@"
}

if ! psql -tAc "SELECT to_regclass('public.invoice') IS NOT NULL" | grep -q t; then
	echo "The tables don't exist yet. Start the app once (./start.sh) so Flyway creates them, then rerun."
	exit 1
fi

customers=$(psql -tAc "SELECT count(*) FROM customer")
if [[ "$customers" != 0 && "$reset" == false ]]; then
	echo "The database already has $customers customer(s). Use ./seed.sh --reset to replace everything with sample data."
	exit 1
fi

{
	echo "BEGIN;"
	if [[ "$reset" == true ]]; then
		# RESTART IDENTITY also restarts invoice_number_seq, which the invoice table owns, so numbers begin at 1001 again.
		echo "TRUNCATE line_item, invoice, vehicle, customer RESTART IDENTITY;"
	fi
	cat <<'SQL'
INSERT INTO shop_settings (id, name, tagline, address, phone)
VALUES (1, 'Autotech Collision & Repair', 'Quality body work since 1998', '1450 Industrial Blvd, Austin, TX 78745', '(512) 555-0142')
ON CONFLICT (id) DO UPDATE
SET name = EXCLUDED.name, tagline = EXCLUDED.tagline, address = EXCLUDED.address, phone = EXCLUDED.phone;

-- Each invoice keeps its own copy of the customer and vehicle details, as the app saves it.
-- Lives only for this session.
CREATE FUNCTION pg_temp.add_invoice(days_ago INTEGER, for_customer BIGINT, for_vehicle BIGINT, odometer INTEGER,
	payment_method TEXT, amount_paid_cents BIGINT, notes TEXT) RETURNS BIGINT LANGUAGE sql AS $fn$
	INSERT INTO invoice (invoice_date, customer_id, vehicle_id, odometer, payment_method, amount_paid_cents, notes,
		customer_name, customer_phone, customer_email, customer_address,
		vehicle_year, vehicle_make, vehicle_model, vehicle_trim, vehicle_plate, vehicle_vin)
	SELECT current_date - $1, c.id, $3, $4, $5, $6, $7,
		c.name, c.phone, c.email, c.address,
		v.model_year, v.make, v.model, v.trim_level, v.plate, v.vin
	FROM customer c LEFT JOIN vehicle v ON v.id = $3
	WHERE c.id = $2
	RETURNING id;
$fn$;

DO $$
DECLARE
	c_maria  BIGINT;
	c_james  BIGINT;
	c_priya  BIGINT;
	c_fleet  BIGINT;
	v_civic  BIGINT;
	v_f150   BIGINT;
	v_camry  BIGINT;
	v_rav4   BIGINT;
	v_transit BIGINT;
	inv      BIGINT;
BEGIN
	INSERT INTO customer (name, phone, email, address)
	VALUES ('Maria Gonzalez', '(512) 555-0187', 'maria.gonzalez@example.com', '802 Elm St, Austin, TX 78704')
	RETURNING id INTO c_maria;
	INSERT INTO customer (name, phone, email, address)
	VALUES ('James Whitfield', '(512) 555-0123', NULL, '15 Ridge Rd, Buda, TX 78610')
	RETURNING id INTO c_james;
	INSERT INTO customer (name, phone, email, address)
	VALUES ('Priya Raman', NULL, 'priya.raman@example.com', NULL)
	RETURNING id INTO c_priya;
	INSERT INTO customer (name, phone, email, address)
	VALUES ('Hill Country Plumbing LLC', '(512) 555-0199', 'office@example.com', '3300 S Congress Ave, Austin, TX 78704')
	RETURNING id INTO c_fleet;

	INSERT INTO vehicle (customer_id, model_year, make, model, plate, vin)
	VALUES (c_maria, 2018, 'Honda', 'Civic', 'LKT4821', '2HGFC2F59JH512345')
	RETURNING id INTO v_civic;
	INSERT INTO vehicle (customer_id, model_year, make, model, plate, vin)
	VALUES (c_james, 2015, 'Ford', 'F-150', 'HRX9902', '1FTEW1EF5FFA67890')
	RETURNING id INTO v_f150;
	INSERT INTO vehicle (customer_id, model_year, make, model, plate, vin)
	VALUES (c_priya, 2021, 'Toyota', 'Camry', 'MNB3317', NULL)
	RETURNING id INTO v_camry;
	INSERT INTO vehicle (customer_id, model_year, make, model, plate, vin)
	VALUES (c_priya, 2012, 'Toyota', 'RAV4', NULL, NULL)
	RETURNING id INTO v_rav4;
	INSERT INTO vehicle (customer_id, model_year, make, model, plate, vin)
	VALUES (c_fleet, 2020, 'Ford', 'Transit 250', 'FLT0042', '1FTBR1C82LKA11223')
	RETURNING id INTO v_transit;

	-- Paid in full: front bumper replacement.
	inv := pg_temp.add_invoice(41, c_maria, v_civic, 68412, 'CARD', 148631, 'Customer declined headlight restoration.');
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'PART',  'Front bumper cover (OEM)',        1,    42850, NULL, 0),
		(inv, 'PART',  'Bumper absorber',                 1,     8995, NULL, 1),
		(inv, 'PART',  'Paint and materials',             1,    18500, 'Color code NH-883P', 2),
		(inv, 'LABOR', 'Remove and replace front bumper', 2.5,  9500, NULL, 3),
		(inv, 'LABOR', 'Refinish bumper, blend fenders',  4.4,   9500, NULL, 4);

	-- Repeat visit by the same customer and car.
	inv := pg_temp.add_invoice(5, c_maria, v_civic, 70105, 'CASH', 9500, NULL);
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'LABOR', 'Realign front bumper clips', 1, 9500, NULL, 0);

	-- Partly paid: tailgate and rear quarter repair.
	inv := pg_temp.add_invoice(18, c_james, v_f150, 142077, 'CHECK', 50000, 'Deposit by check #1043. Balance due at pickup.');
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'PART',  'Tailgate shell (aftermarket)',     1,    61000, NULL, 0),
		(inv, 'PART',  'Tailgate handle',                  1,     3450, NULL, 1),
		(inv, 'LABOR', 'Repair left rear quarter panel',   3,     9500, 'Dent pull and filler', 2),
		(inv, 'LABOR', 'Transfer tailgate components',     1.5,   9500, NULL, 3),
		(inv, 'LABOR', 'Refinish tailgate and quarter',    5,     9500, NULL, 4);

	-- Unpaid, no payment method yet.
	inv := pg_temp.add_invoice(3, c_priya, v_camry, 23950, NULL, 0, NULL);
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'PART',  'Passenger mirror assembly, heated', 1,  28775, NULL, 0),
		(inv, 'LABOR', 'Replace mirror and calibrate',      1,   9500, NULL, 1);

	-- Small cash job on a vehicle without plate or VIN.
	inv := pg_temp.add_invoice(1, c_priya, v_rav4, NULL, 'CASH', 19000, NULL);
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'LABOR', 'Paintless dent repair, driver door', 2, 9500, NULL, 0);

	-- Fleet customer, two invoices, one without a vehicle attached.
	inv := pg_temp.add_invoice(9, c_fleet, v_transit, 87210, 'OTHER', 112650, 'Paid by ACH. PO 7781.');
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'PART',  'Sliding door roller kit',           1,  18900, NULL, 0),
		(inv, 'PART',  'Side step, passenger',              1,  42250, NULL, 1),
		(inv, 'LABOR', 'Replace roller kit, adjust door',   2,   9500, NULL, 2),
		(inv, 'LABOR', 'Install side step',                 1,   9500, NULL, 3),
		(inv, 'LABOR', 'Diagnose rattle',                   0.5, 9500, NULL, 4);

	inv := pg_temp.add_invoice(0, c_fleet, NULL, NULL, NULL, 0, 'Estimate converted to invoice; vehicle TBD.');
	INSERT INTO line_item (invoice_id, type, description, quantity, unit_price_cents, notes, sort_order) VALUES
		(inv, 'PART',  'Bed liner spray, per vehicle',      3,  45000, NULL, 0),
		(inv, 'LABOR', 'Prep and apply bed liner',          6,   9500, NULL, 1);
END $$;
SQL
	echo "COMMIT;"
} | psql

psql -c "SELECT (SELECT count(*) FROM customer) AS customers, (SELECT count(*) FROM vehicle) AS vehicles, (SELECT count(*) FROM invoice) AS invoices, (SELECT count(*) FROM line_item) AS line_items"

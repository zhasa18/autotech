-- A flat line has no quantity: unit_price_cents is its whole amount.
ALTER TABLE line_item ALTER COLUMN quantity DROP NOT NULL;

ALTER TABLE line_item DROP CONSTRAINT ck_line_item_quantity_positive;
ALTER TABLE line_item ADD CONSTRAINT ck_line_item_quantity_positive CHECK (quantity IS NULL OR quantity > 0);

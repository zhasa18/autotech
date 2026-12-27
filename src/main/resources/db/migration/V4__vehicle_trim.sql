-- Named trim_level because TRIM is also an SQL function.
ALTER TABLE vehicle ADD COLUMN trim_level VARCHAR(50);

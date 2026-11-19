CREATE TABLE shop_settings (
    id       SMALLINT PRIMARY KEY CONSTRAINT ck_shop_settings_single_row CHECK (id = 1),
    name     VARCHAR(200),
    tagline  VARCHAR(200),
    address  VARCHAR(300),
    phone    VARCHAR(30),
    version  BIGINT NOT NULL DEFAULT 0
);

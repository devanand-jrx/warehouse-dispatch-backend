ALTER TABLE product ADD COLUMN reserved INT DEFAULT 0 NOT NULL;

ALTER TABLE product ADD CONSTRAINT ck_product_reserved_within_on_hand CHECK (reserved >= 0 AND reserved <= on_hand);

ALTER TABLE dispatch_order ADD COLUMN shipped_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE dispatch_order ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_dispatch_order_shipped_at ON dispatch_order (shipped_at);

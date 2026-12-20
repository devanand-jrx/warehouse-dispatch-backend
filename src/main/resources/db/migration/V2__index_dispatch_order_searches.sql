CREATE INDEX idx_dispatch_order_created_id ON dispatch_order (created_at, id);

CREATE INDEX idx_dispatch_order_status_created_id ON dispatch_order (status, created_at, id);

CREATE INDEX idx_dispatch_order_status_destination_created_id ON dispatch_order (status, destination, created_at, id);

CREATE INDEX idx_dispatch_order_destination_created_id ON dispatch_order (destination, created_at, id);

CREATE INDEX idx_dispatch_order_customer_ref_created_id ON dispatch_order (customer_reference, created_at, id);

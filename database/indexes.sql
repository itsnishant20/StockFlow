-- =====================================================================
-- StockFlow — Indexes (run after schema.sql)
-- =====================================================================
USE stockflow_db;

-- Lookup / foreign-key access paths
CREATE INDEX idx_products_category   ON products(category_id);
CREATE INDEX idx_products_active     ON products(active);
CREATE INDEX idx_products_name       ON products(name);

CREATE INDEX idx_inventory_warehouse ON inventory(warehouse_id);
CREATE INDEX idx_inventory_available ON inventory(available_qty);

CREATE INDEX idx_movements_created   ON stock_movements(created_at);
CREATE INDEX idx_movements_product   ON stock_movements(product_id, warehouse_id);

CREATE INDEX idx_po_status           ON purchase_orders(status);
CREATE INDEX idx_po_supplier         ON purchase_orders(supplier_id);
CREATE INDEX idx_poi_product         ON purchase_order_items(product_id);

CREATE INDEX idx_so_status           ON sales_orders(status);
CREATE INDEX idx_so_customer         ON sales_orders(customer_id);
CREATE INDEX idx_so_date             ON sales_orders(order_date);
CREATE INDEX idx_oi_order            ON order_items(sales_order_id);
CREATE INDEX idx_oi_product          ON order_items(product_id);

CREATE INDEX idx_payments_status     ON payments(status);
CREATE INDEX idx_payments_order      ON payments(sales_order_id);
CREATE INDEX idx_payments_paid_at    ON payments(paid_at);

CREATE INDEX idx_audit_entity        ON audit_logs(entity_type, entity_id);
CREATE INDEX idx_audit_created       ON audit_logs(created_at);
CREATE INDEX idx_audit_user          ON audit_logs(user_id);

CREATE INDEX idx_users_active        ON users(active);

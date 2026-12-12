-- =====================================================================
-- StockFlow — Views (run after schema.sql + sample_data.sql optional)
-- =====================================================================
USE stockflow_db;

-- Current stock position per product per warehouse
DROP VIEW IF EXISTS v_inventory_position;
CREATE VIEW v_inventory_position AS
SELECT i.id            AS inventory_id,
       p.id            AS product_id,
       p.sku,
       p.name          AS product_name,
       p.reorder_level,
       w.id            AS warehouse_id,
       w.code          AS warehouse_code,
       i.physical_qty,
       i.reserved_qty,
       i.available_qty,
       (i.available_qty <= p.reorder_level) AS is_low_stock
FROM inventory i
JOIN products   p ON p.id = i.product_id
JOIN warehouses w ON w.id = i.warehouse_id;

-- Aggregated availability per product across all warehouses
DROP VIEW IF EXISTS v_product_stock_summary;
CREATE VIEW v_product_stock_summary AS
SELECT p.id            AS product_id,
       p.sku,
       p.name          AS product_name,
       p.unit_price,
       p.reorder_level,
       COALESCE(SUM(i.physical_qty), 0)   AS total_physical,
       COALESCE(SUM(i.reserved_qty), 0)   AS total_reserved,
       COALESCE(SUM(i.available_qty), 0)  AS total_available,
       (COALESCE(SUM(i.available_qty), 0) <= p.reorder_level) AS is_low_stock
FROM products p
LEFT JOIN inventory i ON i.product_id = p.id
WHERE p.active = 1
GROUP BY p.id, p.sku, p.name, p.unit_price, p.reorder_level;

-- Sales order lines enriched with product/customer/warehouse info
DROP VIEW IF EXISTS v_order_details;
CREATE VIEW v_order_details AS
SELECT so.id            AS order_id,
       so.order_number,
       so.status,
       so.order_date,
       c.code           AS customer_code,
       c.name           AS customer_name,
       w.code           AS warehouse_code,
       oi.product_id,
       p.sku,
       p.name           AS product_name,
       oi.quantity,
       oi.unit_price,
       oi.line_total,
       so.subtotal,
       so.tax,
       so.total
FROM sales_orders so
JOIN customers    c  ON c.id  = so.customer_id
JOIN warehouses   w  ON w.id  = so.warehouse_id
JOIN order_items  oi ON oi.sales_order_id = so.id
JOIN products     p  ON p.id  = oi.product_id;

-- Revenue per month using window functions for running totals
DROP VIEW IF EXISTS v_monthly_revenue;
CREATE VIEW v_monthly_revenue AS
WITH monthly AS (
    SELECT DATE_FORMAT(paid_at, '%Y-%m') AS month,
           COALESCE(SUM(amount), 0)      AS revenue,
           COUNT(*)                      AS payments
    FROM payments
    WHERE status = 'COMPLETED'
    GROUP BY month
)
SELECT month,
       revenue,
       payments,
       SUM(revenue) OVER (ORDER BY month
                          ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS running_revenue
FROM monthly;

-- Top selling products ranked with window functions
DROP VIEW IF EXISTS v_top_products;
CREATE VIEW v_top_products AS
WITH sales AS (
    SELECT p.id AS product_id, p.sku, p.name,
           SUM(oi.quantity)   AS units_sold,
           SUM(oi.line_total) AS revenue
    FROM order_items oi
    JOIN sales_orders so ON so.id = oi.sales_order_id AND so.status <> 'CANCELLED'
    JOIN products p        ON p.id = oi.product_id
    GROUP BY p.id, p.sku, p.name
)
SELECT product_id, sku, name, units_sold, revenue,
       RANK() OVER (ORDER BY units_sold DESC) AS sales_rank
FROM sales;

-- Low stock report across warehouses
DROP VIEW IF EXISTS v_low_stock_report;
CREATE VIEW v_low_stock_report AS
SELECT p.sku, p.name AS product_name, w.code AS warehouse_code,
       i.physical_qty, i.reserved_qty, i.available_qty, p.reorder_level,
       (p.reorder_level - i.available_qty) AS shortage
FROM inventory i
JOIN products   p ON p.id = i.product_id
JOIN warehouses w ON w.id = i.warehouse_id
WHERE i.available_qty <= p.reorder_level
ORDER BY i.available_qty ASC;

-- Purchase order fulfilment status per PO
DROP VIEW IF EXISTS v_po_fulfilment;
CREATE VIEW v_po_fulfilment AS
SELECT po.id, po.po_number, po.status, s.name AS supplier_name,
       w.code AS warehouse_code,
       SUM(poi.quantity_ordered)  AS total_ordered,
       SUM(poi.quantity_received) AS total_received,
       SUM(poi.quantity_ordered - poi.quantity_received) AS outstanding
FROM purchase_orders po
JOIN suppliers s           ON s.id = po.supplier_id
JOIN warehouses w          ON w.id = po.warehouse_id
JOIN purchase_order_items poi ON poi.purchase_order_id = po.id
GROUP BY po.id, po.po_number, po.status, s.name, w.code;

-- Recent audit trail joined with users
DROP VIEW IF EXISTS v_audit_trail;
CREATE VIEW v_audit_trail AS
SELECT a.id, a.action, a.entity_type, a.entity_id, a.details,
       u.username, a.ip_address, a.created_at
FROM audit_logs a
LEFT JOIN users u ON u.id = a.user_id
ORDER BY a.created_at DESC;

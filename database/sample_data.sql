-- =====================================================================
-- StockFlow — Sample data (run AFTER schema.sql, indexes.sql,
-- procedures.sql, triggers.sql, views.sql)
-- Default logins (change immediately in production):
--   admin   / StockFlow@123   (ADMIN + MANAGER)
--   manager / manager123      (MANAGER)
--   staff   / staff123        (STAFF)
-- Passwords are BCrypt hashes ($2a$10$...).
-- =====================================================================
USE stockflow_db;

-- Roles ----------------------------------------------------------------
INSERT INTO roles (name, description) VALUES
    ('ADMIN',   'Full system access'),
    ('MANAGER', 'Manage products, inventory, orders and purchases'),
    ('STAFF',   'Create orders, receive stock, view data')
ON DUPLICATE KEY UPDATE description = VALUES(description);

-- Users ----------------------------------------------------------------
INSERT INTO users (username, email, password, first_name, last_name, active) VALUES
    ('admin',   'admin@stockflow.local',   '$2a$10$74JlrL/3J0zCunOKyOKu2OjFY2whZuTZFMkeqbHHHr2rBrM8zzYE.',  'System',    'Administrator', 1),
    ('manager', 'manager@stockflow.local', '$2a$10$vHxFc.1ffVY7BHZeNnKcP.BfzRGPMBIKEtZPtlPKuxxZCFwp1IWvG',  'Maya',      'Manager',       1),
    ('staff',   'staff@stockflow.local',   '$2a$10$M6o3LE5wRU02UqlGXL2dIO.AVAoqDpxQLm1TU/S6cWSWGAk2mhTSO',  'Sam',       'Staff',         1)
ON DUPLICATE KEY UPDATE email = VALUES(email);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'ADMIN'
WHERE u.username = 'admin'
ON DUPLICATE KEY UPDATE user_id = user_id;
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'MANAGER'
WHERE u.username IN ('admin','manager')
ON DUPLICATE KEY UPDATE user_id = user_id;
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'STAFF'
WHERE u.username = 'staff'
ON DUPLICATE KEY UPDATE user_id = user_id;

-- Categories -----------------------------------------------------------
INSERT INTO categories (name, description) VALUES
    ('Electronics',  'Consumer electronics and components'),
    ('Apparel',      'Clothing and footwear'),
    ('Home & Living','Household goods and furniture'),
    ('Grocery',      'Food and beverage products'),
    ('Office Supplies','Stationery and office equipment')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- Warehouses -----------------------------------------------------------
INSERT INTO warehouses (code, name, address, city, manager_name) VALUES
    ('WH-NORTH', 'North Hub',   '12 Industrial Ave',  'Delhi',    'Ravi Kumar'),
    ('WH-SOUTH', 'South Hub',   '88 Harbor Road',     'Chennai',  'Priya Nair'),
    ('WH-WEST',  'West Depot',  '5 Logistics Park',   'Mumbai',   'Arjun Mehta')
ON DUPLICATE KEY UPDATE code = code;

-- Suppliers ------------------------------------------------------------
INSERT INTO suppliers (code, name, contact_name, email, phone, address) VALUES
    ('SUP-001', 'TechSource Inc.',    'Linda Chen',    'sales@techsource.example',  '+1-555-0101', '220 Tech Blvd, Austin TX'),
    ('SUP-002', 'FreshFarm Co.',      'Tom Becker',    'orders@freshfarm.example',  '+1-555-0102', '9 Farm Lane, Salinas CA'),
    ('SUP-003', 'UrbanTextiles Ltd.', 'Sara Ali',      'export@urbantextiles.example',' +44-20-7946', '14 Mill Street, Leeds UK'),
    ('SUP-004', 'HomeEssence GmbH',   'Jonas Weber',   'vertrieb@homeessence.example',' +49-30-1234',  '77 Handelstrasse, Berlin')
ON DUPLICATE KEY UPDATE code = code;

-- Customers ------------------------------------------------------------
INSERT INTO customers (code, name, contact_name, email, phone, address) VALUES
    ('CUS-001', 'Acme Retail',        'Bob Stone',   'bob@acmeretail.example',   '+1-555-1001', '1 Market St, New York NY'),
    ('CUS-002', 'GreenGrocers',       'Emma Green',  'emma@greengrocers.example',' +1-555-1002', '42 Fresh Ave, Portland OR'),
    ('CUS-003', 'CityOffice Supplies','Raj Patel',   'raj@cityoffice.example',   '+1-555-1003', '9 Corporate Dr, Chicago IL'),
    ('CUS-004', 'TechHaven',          'Lena Fox',    'lena@techhaven.example',   '+1-555-1004', '77 Silicon Way, San Jose CA')
ON DUPLICATE KEY UPDATE code = code;

-- Products -------------------------------------------------------------
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'ELEC-001', 'Wireless Mouse',      'Ergonomic 2.4GHz wireless mouse', c.id, 24.99,  11.50, 20, 'pcs' FROM categories c WHERE c.name='Electronics'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'ELEC-002', 'USB-C Hub 7-in-1',     'HDMI/USB-C/SD card hub',          c.id, 39.99,  18.00, 15, 'pcs' FROM categories c WHERE c.name='Electronics'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'ELEC-003', 'Noise-Cancel Headset','Bluetooth ANC headset',           c.id, 129.00, 62.00, 10, 'pcs' FROM categories c WHERE c.name='Electronics'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'APP-001',  'Cotton T-Shirt',      'Unisex organic cotton tee',        c.id, 14.50,   5.00, 50, 'pcs' FROM categories c WHERE c.name='Apparel'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'APP-002',  'Running Shoes',       'Lightweight running shoes',        c.id, 89.99,  40.00, 25, 'pair' FROM categories c WHERE c.name='Apparel'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'HOME-001', 'Ceramic Vase',        'Handmade decorative vase',         c.id, 34.00,  15.00, 12, 'pcs' FROM categories c WHERE c.name='Home & Living'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'GRO-001',  'Arabica Coffee 1kg',  'Whole bean medium roast',          c.id, 18.75,   9.00, 40, 'bag' FROM categories c WHERE c.name='Grocery'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'GRO-002',  'Green Tea 100 bags',  'Premium sencha tea bags',          c.id, 12.99,   4.50, 60, 'box' FROM categories c WHERE c.name='Grocery'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'OFF-001',  'Ballpoint Pens (12)', 'Blue ink retractable pens',        c.id, 6.49,    2.10, 100,'box' FROM categories c WHERE c.name='Office Supplies'
ON DUPLICATE KEY UPDATE name = VALUES(name);
INSERT INTO products (sku, name, description, category_id, unit_price, cost_price, reorder_level, unit)
SELECT 'OFF-002',  'A4 Paper Ream',       '80gsm bright white paper',         c.id, 8.99,    3.75, 80, 'ream' FROM categories c WHERE c.name='Office Supplies'
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- Opening stock --------------------------------------------------------
-- WH-NORTH
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 120, 0 FROM products p, warehouses w WHERE p.sku='ELEC-001' AND w.code='WH-NORTH'
ON DUPLICATE KEY UPDATE physical_qty = 120;
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 60, 10 FROM products p, warehouses w WHERE p.sku='ELEC-003' AND w.code='WH-NORTH'
ON DUPLICATE KEY UPDATE physical_qty = 60, reserved_qty = 10;
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 300, 0 FROM products p, warehouses w WHERE p.sku='APP-001' AND w.code='WH-NORTH'
ON DUPLICATE KEY UPDATE physical_qty = 300;
-- WH-SOUTH
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 45, 0 FROM products p, warehouses w WHERE p.sku='ELEC-001' AND w.code='WH-SOUTH'
ON DUPLICATE KEY UPDATE physical_qty = 45;
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 200, 25 FROM products p, warehouses w WHERE p.sku='GRO-001' AND w.code='WH-SOUTH'
ON DUPLICATE KEY UPDATE physical_qty = 200, reserved_qty = 25;
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 8, 0 FROM products p, warehouses w WHERE p.sku='APP-002' AND w.code='WH-SOUTH'
ON DUPLICATE KEY UPDATE physical_qty = 8;
-- WH-WEST
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 500, 0 FROM products p, warehouses w WHERE p.sku='OFF-001' AND w.code='WH-WEST'
ON DUPLICATE KEY UPDATE physical_qty = 500;
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 90, 0 FROM products p, warehouses w WHERE p.sku='HOME-001' AND w.code='WH-WEST'
ON DUPLICATE KEY UPDATE physical_qty = 90;
INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
SELECT p.id, w.id, 3, 0 FROM products p, warehouses w WHERE p.sku='GRO-002' AND w.code='WH-WEST'
ON DUPLICATE KEY UPDATE physical_qty = 3;

-- A completed historical order + payment so dashboards show real data --
INSERT INTO sales_orders
    (order_number, customer_id, warehouse_id, status, order_date,
     subtotal, tax, total, shipping_address, created_by)
SELECT 'SO-SEED-0001', c.id, w.id, 'DELIVERED', DATE_SUB(NOW(), INTERVAL 20 DAY),
       114.46, 0.00, 114.46, '1 Market St, New York NY', u.id
FROM customers c, warehouses w, users u
WHERE c.code='CUS-001' AND w.code='WH-NORTH' AND u.username='admin'
ON DUPLICATE KEY UPDATE order_number = order_number;

INSERT INTO order_items (sales_order_id, product_id, quantity, unit_price, line_total)
SELECT so.id, p.id, 4, 24.99, 99.96 FROM sales_orders so, products p
WHERE so.order_number='SO-SEED-0001' AND p.sku='ELEC-001'
  AND NOT EXISTS (SELECT 1 FROM order_items oi WHERE oi.sales_order_id = so.id);
INSERT INTO order_items (sales_order_id, product_id, quantity, unit_price, line_total)
SELECT so.id, p.id, 1, 14.50, 14.50 FROM sales_orders so, products p
WHERE so.order_number='SO-SEED-0001' AND p.sku='APP-001'
  AND NOT EXISTS (SELECT 1 FROM order_items oi WHERE oi.sales_order_id = so.id AND oi.product_id = p.id);

UPDATE sales_orders so
JOIN (SELECT sales_order_id, SUM(line_total) s FROM order_items GROUP BY sales_order_id) t
  ON t.sales_order_id = so.id
SET so.subtotal = t.s, so.total = t.s
WHERE so.order_number = 'SO-SEED-0001';

INSERT INTO payments (payment_number, sales_order_id, amount, method, status, transaction_id, paid_at, processed_by)
SELECT 'PAY-SEED-0001', so.id, so.total, 'SIMULATED', 'COMPLETED',
       'SIM-SEED-0001', DATE_SUB(NOW(), INTERVAL 20 DAY), u.id
FROM sales_orders so, users u
WHERE so.order_number='SO-SEED-0001' AND u.username='admin'
  AND NOT EXISTS (SELECT 1 FROM payments py WHERE py.sales_order_id = so.id);

-- Audit trail seed -----------------------------------------------------
INSERT INTO audit_logs (user_id, action, entity_type, entity_id, details, created_at)
SELECT u.id, 'SYSTEM', 'DATABASE', NULL, 'Sample data initialised', NOW()
FROM users u WHERE u.username='admin'
  AND NOT EXISTS (SELECT 1 FROM audit_logs WHERE action='SYSTEM');

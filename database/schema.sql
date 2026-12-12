-- =====================================================================
-- StockFlow — Core schema for stockflow_db (MySQL 8)
-- Run order: schema.sql -> indexes.sql -> procedures.sql -> triggers.sql
--            -> views.sql -> sample_data.sql
-- =====================================================================
CREATE DATABASE IF NOT EXISTS stockflow_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE stockflow_db;

-- ---------------------------------------------------------------------
-- RBAC
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS roles (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(30)  NOT NULL UNIQUE,
    description VARCHAR(200) NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS users (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(60)  NOT NULL UNIQUE,
    email       VARCHAR(120) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,               -- BCrypt hash only
    first_name  VARCHAR(60)  NOT NULL,
    last_name   VARCHAR(60)  NOT NULL,
    active      TINYINT(1)   NOT NULL DEFAULT 1,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_users_email_format CHECK (email LIKE '%_@_%.__%')
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT UNSIGNED NOT NULL,
    role_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- Catalog
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(300) NULL,
    active      TINYINT(1)   NOT NULL DEFAULT 1
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS warehouses (
    id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(30)  NOT NULL UNIQUE,
    name         VARCHAR(150) NOT NULL,
    address      VARCHAR(300) NULL,
    city         VARCHAR(100) NULL,
    manager_name VARCHAR(120) NULL,
    active       TINYINT(1)   NOT NULL DEFAULT 1
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS suppliers (
    id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(30)  NOT NULL UNIQUE,
    name         VARCHAR(150) NOT NULL,
    contact_name VARCHAR(120) NULL,
    email        VARCHAR(120) NULL,
    phone        VARCHAR(30)  NULL,
    address      VARCHAR(300) NULL,
    active       TINYINT(1)   NOT NULL DEFAULT 1
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS customers (
    id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(30)  NOT NULL UNIQUE,
    name         VARCHAR(150) NOT NULL,
    contact_name VARCHAR(120) NULL,
    email        VARCHAR(120) NULL,
    phone        VARCHAR(30)  NULL,
    address      VARCHAR(300) NULL,
    active       TINYINT(1)   NOT NULL DEFAULT 1
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS products (
    id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    sku           VARCHAR(50)   NOT NULL UNIQUE,
    name          VARCHAR(200)  NOT NULL,
    description   VARCHAR(1000) NULL,
    category_id   BIGINT UNSIGNED NOT NULL,
    unit_price    DECIMAL(12,2) NOT NULL,
    cost_price    DECIMAL(12,2) NULL,
    reorder_level INT           NOT NULL DEFAULT 10,
    unit          VARCHAR(20)   NOT NULL DEFAULT 'pcs',
    active        TINYINT(1)    NOT NULL DEFAULT 1,
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_product_category FOREIGN KEY (category_id)
        REFERENCES categories(id),
    CONSTRAINT chk_product_prices CHECK (unit_price >= 0 AND (cost_price IS NULL OR cost_price >= 0)),
    CONSTRAINT chk_reorder CHECK (reorder_level >= 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- Inventory
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS inventory (
    id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    product_id   BIGINT UNSIGNED NOT NULL,
    warehouse_id BIGINT UNSIGNED NOT NULL,
    physical_qty INT           NOT NULL DEFAULT 0,
    reserved_qty INT           NOT NULL DEFAULT 0,
    available_qty INT GENERATED ALWAYS AS (physical_qty - reserved_qty) STORED,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_inventory_product_warehouse UNIQUE (product_id, warehouse_id),
    CONSTRAINT fk_inv_product   FOREIGN KEY (product_id)   REFERENCES products(id),
    CONSTRAINT fk_inv_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT chk_inv_qty CHECK (physical_qty >= 0 AND reserved_qty >= 0
                                  AND reserved_qty <= physical_qty)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stock_movements (
    id             BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    product_id     BIGINT UNSIGNED NOT NULL,
    warehouse_id   BIGINT UNSIGNED NOT NULL,
    type           VARCHAR(20)  NOT NULL,
    quantity       INT          NOT NULL,
    reference_type VARCHAR(40)  NULL,
    reference_id   BIGINT UNSIGNED NULL,
    note           VARCHAR(300) NULL,
    created_by     BIGINT UNSIGNED NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sm_product   FOREIGN KEY (product_id)   REFERENCES products(id),
    CONSTRAINT fk_sm_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_sm_user      FOREIGN KEY (created_by)   REFERENCES users(id),
    CONSTRAINT chk_sm_type CHECK (type IN ('IN','OUT','ADJUSTMENT','RESERVATION','RELEASE')),
    CONSTRAINT chk_sm_qty  CHECK (quantity <> 0 OR type = 'ADJUSTMENT')
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- Purchasing
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS purchase_orders (
    id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    po_number    VARCHAR(30)  NOT NULL UNIQUE,
    supplier_id  BIGINT UNSIGNED NOT NULL,
    warehouse_id BIGINT UNSIGNED NOT NULL,
    status       VARCHAR(25)  NOT NULL DEFAULT 'DRAFT',
    order_date   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expected_date TIMESTAMP   NULL,
    notes        VARCHAR(500) NULL,
    created_by   BIGINT UNSIGNED NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_po_supplier  FOREIGN KEY (supplier_id)  REFERENCES suppliers(id),
    CONSTRAINT fk_po_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_po_user      FOREIGN KEY (created_by)   REFERENCES users(id),
    CONSTRAINT chk_po_status CHECK (status IN
        ('DRAFT','SENT','PARTIALLY_RECEIVED','RECEIVED','CANCELLED'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS purchase_order_items (
    id                BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    purchase_order_id BIGINT UNSIGNED NOT NULL,
    product_id        BIGINT UNSIGNED NOT NULL,
    quantity_ordered  INT           NOT NULL,
    quantity_received INT           NOT NULL DEFAULT 0,
    unit_cost         DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_poi_po      FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_poi_product FOREIGN KEY (product_id)        REFERENCES products(id),
    CONSTRAINT uq_poi_po_product UNIQUE (purchase_order_id, product_id),
    CONSTRAINT chk_poi_qty CHECK (quantity_ordered > 0
                                  AND quantity_received >= 0
                                  AND quantity_received <= quantity_ordered),
    CONSTRAINT chk_poi_cost CHECK (unit_cost >= 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- Sales
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sales_orders (
    id               BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    order_number     VARCHAR(30)   NOT NULL UNIQUE,
    customer_id      BIGINT UNSIGNED NOT NULL,
    warehouse_id     BIGINT UNSIGNED NOT NULL,
    status           VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    order_date       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    subtotal         DECIMAL(12,2) NOT NULL DEFAULT 0,
    tax              DECIMAL(12,2) NOT NULL DEFAULT 0,
    total            DECIMAL(12,2) NOT NULL DEFAULT 0,
    shipping_address VARCHAR(300)  NULL,
    notes            VARCHAR(500)  NULL,
    created_by       BIGINT UNSIGNED NULL,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                       ON UPDATE CURRENT_TIMESTAMP,
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT fk_so_customer  FOREIGN KEY (customer_id)  REFERENCES customers(id),
    CONSTRAINT fk_so_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT fk_so_user      FOREIGN KEY (created_by)   REFERENCES users(id),
    CONSTRAINT chk_so_status CHECK (status IN
        ('PENDING','CONFIRMED','PROCESSING','SHIPPED','DELIVERED','CANCELLED')),
    CONSTRAINT chk_so_amounts CHECK (subtotal >= 0 AND tax >= 0 AND total >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS order_items (
    id             BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    sales_order_id BIGINT UNSIGNED NOT NULL,
    product_id     BIGINT UNSIGNED NOT NULL,
    quantity       INT           NOT NULL,
    unit_price     DECIMAL(12,2) NOT NULL,
    line_total     DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_oi_order   FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_oi_product FOREIGN KEY (product_id)      REFERENCES products(id),
    CONSTRAINT chk_oi_qty CHECK (quantity > 0),
    CONSTRAINT chk_oi_price CHECK (unit_price >= 0 AND line_total >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payments (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    payment_number  VARCHAR(30)   NOT NULL UNIQUE,
    sales_order_id  BIGINT UNSIGNED NOT NULL,
    amount          DECIMAL(12,2) NOT NULL,
    method          VARCHAR(20)   NOT NULL DEFAULT 'SIMULATED',
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    transaction_id  VARCHAR(80)   NULL,
    failure_reason  VARCHAR(300)  NULL,
    paid_at         TIMESTAMP     NULL,
    processed_by    BIGINT UNSIGNED NULL,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pay_order FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id),
    CONSTRAINT fk_pay_user  FOREIGN KEY (processed_by)   REFERENCES users(id),
    CONSTRAINT chk_pay_amount CHECK (amount > 0),
    CONSTRAINT chk_pay_method CHECK (method IN
        ('CREDIT_CARD','BANK_TRANSFER','CASH','SIMULATED')),
    CONSTRAINT chk_pay_status CHECK (status IN
        ('PENDING','COMPLETED','FAILED','REFUNDED'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- Audit
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS audit_logs (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT UNSIGNED NULL,
    action      VARCHAR(60)  NOT NULL,
    entity_type VARCHAR(60)  NULL,
    entity_id   BIGINT UNSIGNED NULL,
    details     VARCHAR(1000) NULL,
    ip_address  VARCHAR(60)  NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

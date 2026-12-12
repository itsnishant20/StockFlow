-- =====================================================================
-- StockFlow — Stored procedures
-- All procedures that mutate stock use SELECT ... FOR UPDATE row locks
-- inside a transaction so concurrent callers cannot oversell.
-- =====================================================================
USE stockflow_db;

DELIMITER //

-- ---------------------------------------------------------------------
-- sp_adjust_inventory: set absolute physical qty for (product, warehouse)
-- p_delta semantics: ADJUSTMENT records the signed delta in movements.
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_adjust_inventory //
CREATE PROCEDURE sp_adjust_inventory(
    IN p_product_id   BIGINT,
    IN p_warehouse_id BIGINT,
    IN p_new_physical INT,
    IN p_user_id      BIGINT,
    IN p_note         VARCHAR(300)
)
BEGIN
    DECLARE v_reserved INT DEFAULT 0;
    DECLARE v_old      INT DEFAULT 0;
    DECLARE v_delta    INT DEFAULT 0;

    START TRANSACTION;

    SELECT physical_qty, reserved_qty INTO v_old, v_reserved
    FROM inventory
    WHERE product_id = p_product_id AND warehouse_id = p_warehouse_id
    FOR UPDATE;

    IF v_old IS NULL THEN
        -- no row yet: create it
        INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
        VALUES (p_product_id, p_warehouse_id, p_new_physical, 0);
        SET v_delta = p_new_physical;
    ELSE
        IF p_new_physical < v_reserved THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'New physical qty cannot be below reserved qty';
        END IF;
        SET v_delta = p_new_physical - v_old;
        UPDATE inventory
        SET physical_qty = p_new_physical
        WHERE product_id = p_product_id AND warehouse_id = p_warehouse_id;
    END IF;

    INSERT INTO stock_movements
        (product_id, warehouse_id, type, quantity, reference_type, note, created_by)
    VALUES
        (p_product_id, p_warehouse_id, 'ADJUSTMENT', v_delta,
         'INVENTORY', p_note, p_user_id);

    COMMIT;
END //

-- ---------------------------------------------------------------------
-- sp_reserve_stock: reserve qty units (order path). Fails if unavailable.
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reserve_stock //
CREATE PROCEDURE sp_reserve_stock(
    IN p_product_id   BIGINT,
    IN p_warehouse_id BIGINT,
    IN p_quantity     INT,
    IN p_ref_type     VARCHAR(40),
    IN p_ref_id       BIGINT,
    IN p_user_id      BIGINT,
    IN p_note         VARCHAR(300)
)
BEGIN
    DECLARE v_physical INT DEFAULT 0;
    DECLARE v_reserved INT DEFAULT 0;
    DECLARE v_avail    INT DEFAULT 0;

    START TRANSACTION;

    SELECT physical_qty, reserved_qty
      INTO v_physical, v_reserved
    FROM inventory
    WHERE product_id = p_product_id AND warehouse_id = p_warehouse_id
    FOR UPDATE;

    IF v_physical IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'No inventory row for product/warehouse';
    END IF;

    SET v_avail = v_physical - v_reserved;
    IF v_avail < p_quantity THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Insufficient available stock';
    END IF;

    UPDATE inventory
    SET reserved_qty = reserved_qty + p_quantity
    WHERE product_id = p_product_id AND warehouse_id = p_warehouse_id;

    INSERT INTO stock_movements
        (product_id, warehouse_id, type, quantity, reference_type, reference_id, note, created_by)
    VALUES
        (p_product_id, p_warehouse_id, 'RESERVATION', p_quantity,
         p_ref_type, p_ref_id, p_note, p_user_id);

    COMMIT;
END //

-- ---------------------------------------------------------------------
-- sp_release_stock: release reserved qty (order cancel / rollback)
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_release_stock //
CREATE PROCEDURE sp_release_stock(
    IN p_product_id   BIGINT,
    IN p_warehouse_id BIGINT,
    IN p_quantity     INT,
    IN p_ref_type     VARCHAR(40),
    IN p_ref_id       BIGINT,
    IN p_user_id      BIGINT,
    IN p_note         VARCHAR(300)
)
BEGIN
    DECLARE v_reserved INT DEFAULT 0;

    START TRANSACTION;

    SELECT reserved_qty INTO v_reserved
    FROM inventory
    WHERE product_id = p_product_id AND warehouse_id = p_warehouse_id
    FOR UPDATE;

    IF v_reserved IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'No inventory row for product/warehouse';
    END IF;

    UPDATE inventory
    SET reserved_qty = GREATEST(0, reserved_qty - p_quantity)
    WHERE product_id = p_product_id AND warehouse_id = p_warehouse_id;

    INSERT INTO stock_movements
        (product_id, warehouse_id, type, quantity, reference_type, reference_id, note, created_by)
    VALUES
        (p_product_id, p_warehouse_id, 'RELEASE', LEAST(p_quantity, v_reserved),
         p_ref_type, p_ref_id, p_note, p_user_id);

    COMMIT;
END //

-- ---------------------------------------------------------------------
-- sp_receive_purchase_order: stock-in all outstanding quantities of a PO
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_receive_purchase_order //
CREATE PROCEDURE sp_receive_purchase_order(
    IN p_po_id    BIGINT,
    IN p_user_id  BIGINT,
    IN p_note     VARCHAR(300)
)
BEGIN
    DECLARE v_status VARCHAR(25);
    DECLARE v_wh     BIGINT;

    START TRANSACTION;

    SELECT status, warehouse_id INTO v_status, v_wh
    FROM purchase_orders WHERE id = p_po_id FOR UPDATE;

    IF v_status IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Purchase order not found';
    END IF;
    IF v_status NOT IN ('SENT','PARTIALLY_RECEIVED') THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'PO cannot be received in current status';
    END IF;

    -- 1) stock-in outstanding quantities into inventory
    INSERT INTO inventory (product_id, warehouse_id, physical_qty, reserved_qty)
    SELECT poi.product_id, v_wh, (poi.quantity_ordered - poi.quantity_received), 0
    FROM purchase_order_items poi
    WHERE poi.purchase_order_id = p_po_id
      AND (poi.quantity_ordered - poi.quantity_received) > 0
    ON DUPLICATE KEY UPDATE
        physical_qty = physical_qty + VALUES(physical_qty);

    -- 2) movement rows for audit trail
    INSERT INTO stock_movements
        (product_id, warehouse_id, type, quantity, reference_type, reference_id, note, created_by)
    SELECT poi.product_id, v_wh, 'IN', (poi.quantity_ordered - poi.quantity_received),
           'PURCHASE_ORDER', p_po_id, p_note, p_user_id
    FROM purchase_order_items poi
    WHERE poi.purchase_order_id = p_po_id
      AND (poi.quantity_ordered - poi.quantity_received) > 0;

    -- 3) mark items fully received
    UPDATE purchase_order_items
    SET quantity_received = quantity_ordered
    WHERE purchase_order_id = p_po_id;

    -- 4) PO status
    UPDATE purchase_orders
    SET status = 'RECEIVED'
    WHERE id = p_po_id;

    COMMIT;
END //

DELIMITER ;

-- =====================================================================
-- StockFlow — Triggers
-- =====================================================================
USE stockflow_db;

DELIMITER //

-- Keep purchase_order_items.quantity_received consistent and PO status
-- in sync when items are received through direct SQL.
DROP TRIGGER IF EXISTS trg_poi_received_check //
CREATE TRIGGER trg_poi_received_check
BEFORE UPDATE ON purchase_order_items
FOR EACH ROW
BEGIN
    IF NEW.quantity_received < 0 OR NEW.quantity_received > NEW.quantity_ordered THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'quantity_received out of bounds';
    END IF;
END //

-- After a PO item is updated, refresh parent PO status:
-- RECEIVED when every item is fully received, PARTIALLY_RECEIVED when
-- at least one item has receipts but not all are complete.
DROP TRIGGER IF EXISTS trg_po_status_sync //
CREATE TRIGGER trg_po_status_sync
AFTER UPDATE ON purchase_order_items
FOR EACH ROW
BEGIN
    DECLARE v_po BIGINT;
    DECLARE v_total INT;
    DECLARE v_done  INT;
    DECLARE v_status VARCHAR(25);

    SET v_po = NEW.purchase_order_id;

    SELECT status INTO v_status
    FROM purchase_orders WHERE id = v_po;

    -- never touch terminal/manual states
    IF v_status NOT IN ('DRAFT','CANCELLED') THEN
        SELECT COUNT(*),
               SUM(CASE WHEN quantity_received >= quantity_ordered THEN 1 ELSE 0 END)
          INTO v_total, v_done
        FROM purchase_order_items
        WHERE purchase_order_id = v_po;

        IF v_done = v_total THEN
            UPDATE purchase_orders SET status = 'RECEIVED' WHERE id = v_po;
        ELSEIF v_done > 0 THEN
            UPDATE purchase_orders SET status = 'PARTIALLY_RECEIVED' WHERE id = v_po;
        END IF;
    END IF;
END //

-- Log every stock movement insert into audit_logs for compliance.
DROP TRIGGER IF EXISTS trg_movements_audit //
CREATE TRIGGER trg_movements_audit
AFTER INSERT ON stock_movements
FOR EACH ROW
BEGIN
    INSERT INTO audit_logs (user_id, action, entity_type, entity_id, details, created_at)
    VALUES (NEW.created_by, 'STOCK_MOVEMENT', 'STOCK_MOVEMENT', NEW.id,
            CONCAT(NEW.type, ' ', NEW.quantity, ' of product_id=', NEW.product_id,
                   ' warehouse_id=', NEW.warehouse_id,
                   COALESCE(CONCAT(' ref=', NEW.reference_type, '#', NEW.reference_id), '')),
            NEW.created_at);
END //

DELIMITER ;

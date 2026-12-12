# StockFlow Database — SQL documentation

All scripts target **MySQL 8** and the `stockflow_db` schema. Run them in this order:

```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/indexes.sql
mysql -u root -p < database/procedures.sql
mysql -u root -p < database/triggers.sql
mysql -u root -p < database/views.sql
mysql -u root -p < database/sample_data.sql
```

## Files

| File | Purpose |
|---|---|
| `schema.sql` | Creates `stockflow_db` and all 17 tables with PKs, FKs, unique/check constraints, generated column `inventory.available_qty`, DECIMAL(12,2) money columns, InnoDB/utf8mb4. |
| `indexes.sql` | Secondary indexes on FKs, status columns, dates and audit lookups. |
| `procedures.sql` | `sp_adjust_inventory`, `sp_reserve_stock`, `sp_release_stock`, `sp_receive_purchase_order` — all use `SELECT … FOR UPDATE` row locks inside transactions. |
| `triggers.sql` | `trg_poi_received_check` (bounds check), `trg_po_status_sync` (auto PO status), `trg_movements_audit` (writes every stock movement into `audit_logs`). |
| `views.sql` | 8 reporting views incl. `v_inventory_position`, `v_product_stock_summary`, `v_monthly_revenue` (window fn), `v_top_products` (RANK window fn), `v_low_stock_report`, `v_po_fulfilment`, `v_audit_trail`. |
| `sample_data.sql` | Roles, 3 users (BCrypt passwords), 5 categories, 3 warehouses, 4 suppliers, 4 customers, 10 products, opening stock and one delivered order + payment. |

## Key design notes

- `inventory.available_qty` is a **generated stored column** (`physical_qty - reserved_qty`).
- `chk_inv_qty` enforces `reserved_qty <= physical_qty` — the database itself prevents overselling even if application logic fails.
- `sales_orders.version` is an optimistic-lock column (`@Version` in JPA).
- `order_items`/`purchase_order_items` cascade-delete with their parent order.
- CTEs + window functions are used in `v_monthly_revenue` and `v_top_products`.

## Sample logins (dev only — change in production)

| User | Password | Roles |
|---|---|---|
| admin | `StockFlow@123` | ADMIN, MANAGER |
| manager | `manager123` | MANAGER |
| staff | `staff123` | STAFF |

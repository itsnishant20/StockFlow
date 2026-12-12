# StockFlow — Entity Relationship Diagram

```mermaid
erDiagram
    roles ||--o{ user_roles : has
    users ||--o{ user_roles : has
    users ||--o{ audit_logs : performs
    users ||--o{ stock_movements : creates
    users ||--o{ sales_orders : creates
    users ||--o{ purchase_orders : creates
    users ||--o{ payments : processes

    categories ||--o{ products : categorizes
    products ||--o{ inventory : stocked_in
    warehouses ||--o{ inventory : holds
    products ||--o{ stock_movements : moves
    warehouses ||--o{ stock_movements : location

    suppliers ||--o{ purchase_orders : supplies
    warehouses ||--o{ purchase_orders : receives_into
    purchase_orders ||--o{ purchase_order_items : contains
    products ||--o{ purchase_order_items : ordered_as

    customers ||--o{ sales_orders : places
    warehouses ||--o{ sales_orders : ships_from
    sales_orders ||--o{ order_items : contains
    products ||--o{ order_items : sold_as
    sales_orders ||--o{ payments : paid_by
```

## Table summary

| Table | Key columns | Constraints |
|---|---|---|
| roles / users / user_roles | RBAC | unique username/email, M:N join |
| categories | name | unique |
| warehouses | code | unique |
| suppliers / customers | code | unique |
| products | sku, category_id, unit_price DECIMAL(12,2) | unique sku, price checks |
| inventory | product_id+warehouse_id UNIQUE, physical_qty, reserved_qty, **available_qty GENERATED** | `reserved <= physical` check |
| stock_movements | type IN/OUT/ADJUSTMENT/RESERVATION/RELEASE | FK to product/warehouse/user |
| purchase_orders / _items | po_number unique, status enum | qty_received <= qty_ordered |
| sales_orders / order_items | order_number unique, status enum, subtotal/tax/total DECIMAL, `version` | amount checks |
| payments | payment_number unique, amount, method, status, transaction_id | amount > 0 |
| audit_logs | user_id, action, entity_type/id, details, ip | FK to users |

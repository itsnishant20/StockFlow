# StockFlow API documentation

Base URL: `http://localhost:8080/api`

All endpoints except `/api/auth/login` require `Authorization: Bearer <jwt>`.
Roles: `ADMIN` > `MANAGER` > `STAFF`.

## Auth

| Method | Path | Body | Notes |
|---|---|---|---|
| POST | `/auth/login` | `{username,password}` | returns `{token, username, fullName, roles, expiresInMs}` |

## Users `/api/users` — ADMIN/MANAGER (writes: ADMIN)

`GET /` (paged) · `GET /me` · `GET /{id}` · `POST /` · `PUT /{id}` · `DELETE /{id}` (deactivate) · `POST /me/password`

User body: `{username,email,password?,firstName,lastName,roleNames[],active}`

## Products `/api/products`

`GET /?search=&categoryId=&activeOnly=&page=&size=` · `GET /{id}` · `POST /` · `PUT /{id}` · `DELETE /{id}` (writes: ADMIN/MANAGER)

Product body: `{sku,name,description,categoryId,unitPrice,costPrice,reorderLevel,unit,active}`

## Categories `/api/categories` — list/create/update/delete (writes: ADMIN/MANAGER)

## Warehouses `/api/warehouses` — list/get/create/update/delete (writes: ADMIN/MANAGER)

## Inventory `/api/inventory`

| Method | Path | Notes |
|---|---|---|
| GET | `/` | paged stock positions |
| GET | `/product/{productId}` | stock per warehouse for a product |
| GET | `/warehouse/{warehouseId}` | stock per product in a warehouse |
| GET | `/low-stock` | rows at/below reorder level |
| GET | `/movements` | paged stock movement history |
| POST | `/{id}/adjust` | `{newPhysicalQty,note}` — ADMIN/MANAGER |
| POST | `/{id}/transfer` | `{toWarehouseId,quantity,note}` — ADMIN/MANAGER |

## Customers `/api/customers`, Suppliers `/api/suppliers`

`GET /?search=&activeOnly=&page=&size=` · `GET /{id}` · `POST /` · `PUT /{id}` · `DELETE /{id}`
Body: `{code,name,contactName,email,phone,address,active}`

## Purchase Orders `/api/purchase-orders`

| Method | Path | Notes |
|---|---|---|
| GET | `/?status=&supplierId=&search=&page=&size=` | |
| GET | `/{id}` | full PO with items |
| POST | `/` | `{supplierId,warehouseId,expectedDate,notes,items:[{productId,quantityOrdered,unitCost}]}` |
| POST | `/{id}/send` | DRAFT → SENT |
| POST | `/{id}/receive` | stocks-in all outstanding qty → RECEIVED/PARTIALLY_RECEIVED |
| POST | `/{id}/cancel` | |

## Sales Orders `/api/orders`

| Method | Path | Notes |
|---|---|---|
| GET | `/?status=&customerId=&search=&page=&size=` | |
| GET | `/{id}` · `GET /number/{orderNumber}` | includes items + payments |
| POST | `/` | `{customerId,warehouseId,shippingAddress,notes,taxRate,items:[{productId,quantity}]}` → PENDING |
| POST | `/{id}/transition?status=` | lifecycle: PENDING→CONFIRMED→PROCESSING→SHIPPED→DELIVERED, or CANCELLED |

Lifecycle side-effects (all transactional, row-locked):
- **CONFIRMED** — reserves stock (`reserved_qty += qty`, RESERVATION movement)
- **SHIPPED** — deducts physical+reserved (`OUT` movement)
- **CANCELLED** — releases reservations (`RELEASE` movement)
- Insufficient stock → `422` with message; illegal transition → `409`.

## Payments `/api/payments` — **simulated gateway**

| Method | Path | Notes |
|---|---|---|
| GET | `/?status=&method=&search=&page=&size=` | |
| GET | `/{id}` · `GET /order/{orderId}` | |
| POST | `/` | `{salesOrderId,amount,method}` — amount must equal order total; COMPLETED auto-confirms a PENDING order |
| POST | `/{id}/refund` | COMPLETED → REFUNDED (ADMIN/MANAGER) |

## Analytics `/api/analytics`

`GET /dashboard` → revenue, order/product/warehouse counts, pending & low-stock counts,
monthly revenue series, top-5 products, warehouse stock distribution, low-stock list, recent orders.

## Audit `/api/audit-logs` — ADMIN/MANAGER

`GET /?action=&entityType=&userId=&page=&size=`

## Error format

```json
{ "status": 409, "error": "Cannot transition order from DELIVERED to SHIPPED" }
```
Validation errors return `400` with a `fields` map.

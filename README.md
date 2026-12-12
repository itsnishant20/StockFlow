# StockFlow

Enterprise **Inventory & Order Management System** — Java 21 · Spring Boot 3.5 · Spring Data JPA · Spring Security + JWT · MySQL 8 · Vanilla JS + Chart.js.

## Features

- **Auth & RBAC** — JWT login, BCrypt passwords, ADMIN / MANAGER / STAFF roles, method-level `@PreAuthorize`.
- **Catalog** — products, categories, warehouses, suppliers, customers (full CRUD + search + pagination).
- **Inventory engine** — multi-warehouse stock with physical / reserved / available quantities, pessimistic row locking (`SELECT … FOR UPDATE`), stock-in/out, reservation, release, adjustments and transfers. Negative stock and overselling are impossible (app checks + DB `CHECK` constraint).
- **Order lifecycle** — `PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED` (+ `CANCELLED`) with transactional side-effects: confirm reserves stock, ship deducts it, cancel releases it. Optimistic locking (`@Version`) + status guard prevents duplicate processing.
- **Purchasing** — purchase orders with DRAFT → SENT → RECEIVED flow; receiving stocks inventory atomically.
- **Payments & refunds** — simulated payment gateway (clearly labelled; swap `PaymentGateway` impl for a real provider), refund support, duplicate-payment prevention.
- **Analytics** — dashboard with revenue, order/product/warehouse stats, monthly revenue chart, top products, low-stock alerts — all computed from MySQL.
- **Audit logs** — every mutating action recorded with user, entity, details and IP; DB trigger also mirrors every stock movement.
- **MySQL power features** — stored procedures (locked stock ops), triggers (PO status sync, movement audit), views (incl. window functions/CTEs), generated column, indexes, check constraints.

## Project layout

```
StockFlow/
├── backend/                  Spring Boot application
│   └── src/main/java/com/stockflow/
│       ├── config/           SecurityConfig, DataInitializer
│       ├── controller/       14 REST controllers
│       ├── dto/              Request/response DTOs (entities never exposed)
│       ├── entity/           16 JPA entities + enums
│       ├── exception/        Global exception handler
│       ├── repository/       Spring Data repositories (locking queries)
│       ├── security/         JWT util/filter, user details, SecurityUtils
│       └── service/          Business services + PaymentGateway
├── database/                 MySQL scripts (see database/README.md)
├── frontend/                 Static SPA (15 pages, no build step)
├── docs/                     API.md, ER.md
└── .env.example
```

## Prerequisites

- **JDK 21**
- **Maven 3.9+** — or just use the included wrapper: `backend\mvnw.cmd` (Windows) / `backend/mvnw` (Linux/Mac)
- **MySQL 8** running locally

## 1 · Database setup

```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/indexes.sql
mysql -u root -p < database/procedures.sql
mysql -u root -p < database/triggers.sql
mysql -u root -p < database/views.sql
mysql -u root -p < database/sample_data.sql
```

(Or skip the scripts — Hibernate `ddl-auto=update` creates the tables; run the scripts afterwards for procedures/views/triggers.)

## 2 · Backend

```bash
cd backend
# set env vars first (PowerShell):
#   $env:DB_URL="jdbc:mysql://localhost:3306/stockflow_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
#   $env:DB_USERNAME="root"; $env:DB_PASSWORD="your_password"; $env:JWT_SECRET="change-me"
mvnw.cmd spring-boot:run   # Windows (or: mvn spring-boot:run if Maven is on PATH)
```

The app listens on `http://localhost:8080`. On first boot it seeds roles and (if `users` is empty) an admin account — password from `ADMIN_INITIAL_PASSWORD` (default random; the `sample_data.sql` script provides `admin / StockFlow@123`).

## 3 · Frontend

Serve `frontend/` with any static server, e.g.:

```bash
cd frontend
python -m http.server 5500
# or: npx serve .   (Node only needed to *serve* static files)
```

Open `http://localhost:5500` → sign in.

> If you host the frontend on a different origin, add it to `CORS_ORIGINS`.

## 4 · Tests

```bash
cd backend
mvn test
```

22 tests: Mockito unit tests for the inventory engine, order lifecycle and payments; H2-backed JPA repository tests; full Spring context test.

## Default credentials (development only)

| User | Password | Roles |
|---|---|---|
| admin | `StockFlow@123` | ADMIN, MANAGER |
| manager | `manager123` | MANAGER |
| staff | `staff123` | STAFF |

## API

See [docs/API.md](docs/API.md). Base: `http://localhost:8080/api` — Postman-ready (login → copy JWT → `Authorization: Bearer`).

## ER diagram

See [docs/ER.md](docs/ER.md).

## Notes & limitations

- **Payments are simulated** (`SimulatedPaymentGateway`) — no real gateway is integrated. Implement `PaymentGateway` and register a different bean to use Stripe/PayPal/etc.
- Refunds mark payments `REFUNDED` but do not auto-restock shipped goods (do it manually via inventory adjust or a return-order flow).
- The frontend is intentionally framework-free vanilla JS; API base URL is `http://localhost:8080/api` in `frontend/assets/js/api.js`.
- Hibernate manages tables in dev (`DDL_AUTO=update`); production should run the SQL scripts and use `DDL_AUTO=validate`.

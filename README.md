# warehouse-dispatch-backend

Backend for a small warehouse: staff manage products, create dispatch orders for customer deliveries, reserve stock on confirmation, ship or cancel orders, and report daily shipments.

Spring Boot 3.4.0 · Java 21 · H2 (in-memory, PostgreSQL mode) · Flyway

## Run

```bash
mvn spring-boot:run          # http://localhost:8080
```

## Test

```bash
mvn test
```

## API

| Method | Path | What |
|---|---|---|
| POST | `/api/products` | Create a product (`sku`, `name`, `unitPrice`, `onHand`, `active`) |
| PUT | `/api/products/{id}` | Update name, price, on-hand stock and active flag |
| GET | `/api/products/{id}` | Get a product, with `reserved` and `available` (on-hand minus reserved) |
| POST | `/api/dispatch-orders` | Create a pending order (`destination`, `customerReference`, `items[{sku, quantity}]`) |
| GET | `/api/dispatch-orders/{id}` | Get an order with its lines, status and value |
| POST | `/api/dispatch-orders/{id}/confirm` | Confirm a pending order: reserve stock for every line, or 409 and reserve nothing |
| GET | `/api/dispatch-orders?status=&destination=&customerReference=&from=&to=&size=&cursor=` | Search orders, newest first; `from`/`to` are IST dates (inclusive); pass `nextCursor` back as `cursor` for the next page |

```bash
curl -X POST localhost:8080/api/products -H 'Content-Type: application/json' \
  -d '{"sku":"BOX-S","name":"Small box","unitPrice":125.00,"onHand":10}'
curl -X POST localhost:8080/api/dispatch-orders -H 'Content-Type: application/json' \
  -d '{"destination":"Kochi","customerReference":"CUST-1","items":[{"sku":"BOX-S","quantity":4}]}'
```

## Error format

Every error response has the same JSON shape:

```json
{ "timestamp": "...", "status": 400, "code": "VALIDATION_FAILED", "message": "...", "path": "/...",
  "fieldErrors": [ { "field": "phone", "message": "must be 10 digits" } ] }
```

## Pull requests

| # | Problem | PR |
|---|---------|----|
| 1 | Products and Dispatch Order API | [#1](../../pull/1) |
| 2 | Dispatch Order Search | [#2](../../pull/2) |
| 3 | Atomic Stock Reservation | [#3](../../pull/3) |
| 4 | Shipment, Cancellation and Dispatch Report | |

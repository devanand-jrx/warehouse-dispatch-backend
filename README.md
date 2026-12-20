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

## Error format

Every error response has the same JSON shape:

```json
{ "timestamp": "...", "status": 400, "code": "VALIDATION_FAILED", "message": "...", "path": "/...",
  "fieldErrors": [ { "field": "phone", "message": "must be 10 digits" } ] }
```

## Pull requests

| # | Problem | PR |
|---|---------|----|
| 1 | Products and Dispatch Order API | |
| 2 | Dispatch Order Search | |
| 3 | Atomic Stock Reservation | |
| 4 | Shipment, Cancellation and Dispatch Report | |

# Limited Drop Reservation Service

A backend service for limited-availability "drops" (tickets, sneaker releases,
table bookings, etc.) that guarantees units are never oversold under
concurrent demand.

## Quick start

```bash
docker-compose up --build
```

The app starts on `http://localhost:8080` once MySQL, Redis, and Kafka
report healthy. Three drops are seeded automatically on first boot.

```bash
# See a seeded drop
curl http://localhost:8080/drops/1

# Place a hold
curl -X POST http://localhost:8080/drops/1/holds \
  -H "Content-Type: application/json" \
  -d '{"customerId":"cust-1","quantity":2}'

# Confirm it
curl -X POST http://localhost:8080/holds/1/confirm

# Or cancel it
curl -X POST http://localhost:8080/holds/1/cancel
```

Kafka broker is reachable at `localhost:9092` from the host if you want to
inspect the `drop.hold.events` topic with a local client (e.g. `kcat`).

## Running tests

```bash
mvn test
```

All tests run against mocked repositories/publishers — no live MySQL, Redis,
or Kafka required.

## API

| Method | Path | Description | Status codes |
|---|---|---|---|
| GET | `/drops/{id}` | Current availability | 200, 404 |
| POST | `/drops/{id}/holds` | Place a hold | 201, 404, 409 |
| POST | `/holds/{id}/confirm` | Confirm a hold | 200, 404, 409 |
| POST | `/holds/{id}/cancel` | Cancel a hold | 200, 404, 409 |

`POST /drops/{id}/holds` body:
```json
{ "customerId": "cust-1", "quantity": 2, "idempotencyKey": "optional-client-generated-key" }
```

## Design decisions

### Preventing overselling: a single atomic conditional UPDATE

This is the core problem in the assignment, so it gets the most deliberate
choice. `DropRepository.decrementAvailableUnits` runs:

```sql
UPDATE drops SET available_units = available_units - :qty
WHERE id = :dropId AND available_units >= :qty
```

MySQL applies the WHERE-guarded write atomically per row. When two hold
requests race for the last unit, only one `UPDATE` can affect a row — the
other gets `rowsAffected == 0` and the service rejects it with `409`. No
application-level locking, no `SELECT ... FOR UPDATE`, no optimistic-locking
retry loop.

**Alternatives considered:**
- `SELECT ... FOR UPDATE` (pessimistic locking) — also correct, but serializes
  every hold request against a drop, which hurts throughput exactly when a
  drop is busiest. Would reach for this if holds needed to touch multiple
  rows atomically in a way a single UPDATE can't express.
- Optimistic locking (`@Version` + retry-on-conflict) — correct, but adds
  retry-loop complexity and wasted work under high contention (many retries
  right when you have the fewest units left, which is the worst case to be
  slow in).

The conditional UPDATE gives the same correctness guarantee as the other two
with the least code and the least contention overhead, so it's the right
default for this scope.

### Hold lifecycle & expiry

Holds are `ACTIVE → CONFIRMED | CANCELLED | EXPIRED`. Expiry is handled two
ways:
1. **Scheduled sweep** (`HoldExpiryScheduler`, default every 5s) — finds
   `ACTIVE` holds past `expiresAt` and releases their units.
2. **Lazy settlement on confirm** — if a customer tries to confirm a hold
   that's already past `expiresAt` but the sweep hasn't run yet, the service
   expires it inline and returns 409, rather than either falsely confirming
   it or leaving the caller in the dark.

**Next iteration:** replace the fixed-interval sweep with a delayed-delivery
mechanism — schedule a "check this hold" signal when the hold is created,
consumed exactly at `expiresAt` (Kafka doesn't have native per-message
delayed delivery the way RabbitMQ's delayed-exchange plugin does, so this
would likely mean a scheduled producer or a dead-letter/retry-topic pattern).
Avoids the periodic full-table scan and the sweep-interval latency, at the
cost of more moving parts. Didn't reach for it here because the sweep is
simpler to reason about and test, and 5s of slack on releasing an abandoned
hold is a fine trade-off at this scale.

### Idempotency

`CreateHoldRequest` accepts an optional client-generated `idempotencyKey`.
If a request with the same key arrives twice (e.g. a client retry after a
timeout), the second call returns the original hold instead of creating a
duplicate or double-decrementing stock.

### Redis usage

Cache-aside on `GET /drops/{id}`, 5s TTL. Reads dominate writes while a drop
is live (customers polling availability), so this is where caching earns its
place. All writes go straight to MySQL through the atomic repository methods
and evict the cache key afterward — the cache is never in the write path, so
it can't become a source of oversell bugs. A 5s TTL trades a small window of
staleness for a large cut in DB read load; tighter if the business needs
fresher numbers, looser if read load becomes the bottleneck.

### Kafka usage

> **Note:** the assignment specifies RabbitMQ. This project uses Kafka
> instead — a deliberate substitution, documented here rather than silent,
> because [fill in your real reason, e.g. "Kafka is the messaging system I
> have the most production experience with" or "wanted to demonstrate
> topic/partition/consumer-group design over exchange/queue design"]. Happy
> to discuss the RabbitMQ-equivalent design in the interview if useful.

A single topic (`drop.hold.events`, 3 partitions) carries all hold lifecycle
events (`HOLD_CREATED`, `HOLD_CONFIRMED`, `HOLD_CANCELLED`, `HOLD_EXPIRED`),
distinguished by an `eventType` field on the payload. Events are keyed by
`dropId`, so all events for a given drop land on the same partition and stay
in emission order for any consumer that cares about per-drop ordering.
Downstream consumers (analytics, notifications, fraud checks) can subscribe
independently without this service knowing about them. Publish failures are
logged, not propagated — the hold's state in MySQL is the source of truth,
and a broker hiccup shouldn't fail a customer-facing request for what is,
here, a side-effect notification.

### Money

`unitPrice` is `BigDecimal`, per the assignment's guidance — avoids float
rounding errors on prices.

## What I'd build next with more time

- **Integration tests** with Testcontainers (real MySQL/Redis/Kafka) to
  load-test the actual race condition with concurrent threads, not just
  verify the service's reaction to a mocked repository result.
- **Per-customer hold limits** — nothing currently stops one customer from
  holding the entire drop.
- **Delayed-delivery mechanism for expiry** instead of the polling sweep, as
  described above.
- **Optimistic UI support** — a `GET /drops/{id}/holds/{customerId}` to let a
  client check their own hold status without needing the hold ID cached
  client-side.
- **Metrics** (Micrometer) on hold success/rejection rates per drop, useful
  for tuning hold TTLs during a live drop.

## Note on local verification

This project was scaffolded and reviewed carefully, but Maven dependency
resolution against Maven Central wasn't available in the environment it was
built in, so it hasn't been compiled/run end-to-end there. Please run
`mvn compile` and `docker-compose up --build` locally as your first step —
flag anything that doesn't come up cleanly and I'll fix it fast.

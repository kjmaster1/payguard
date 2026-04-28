# PayGuard — Real-Time Payment Fraud Detection Platform

![CI](https://github.com/kjmaster1/payguard/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-21-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.4-brightgreen)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-3.9.0-black)

PayGuard is a production-grade microservices platform that evaluates payment transactions in real time using a rule-based fraud detection engine. It demonstrates event-driven architecture, the Strategy design pattern, distributed tracing, and modern Java best practices across four independently deployable services.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     API Gateway  :8080                       │
│              (Spring Cloud Gateway — WebFlux)                │
└───────────┬─────────────────┬──────────────────┬────────────┘
            │                 │                  │
            ▼                 ▼                  ▼
┌──────────────────┐  ┌──────────────┐  ┌────────────────────┐
│ Transaction Svc  │  │ Fraud Engine │  │ Notification Svc   │
│     :8081        │  │    :8082     │  │      :8083         │
│  REST API        │  │ Rule engine  │  │  Alert management  │
│  PostgreSQL      │  │ PostgreSQL   │  │  PostgreSQL        │
└────────┬─────────┘  └──────┬───────┘  └────────────────────┘
         │                   │                   ▲
         │  transactions.    │  fraud.decisions  │
         │  created          └───────────────────┤
         └──────────────────────────────────────►│
                                                 │
                        ┌────────────────────────┘
                        │        Apache Kafka    │
                        └────────────────────────
```

### Event Flow

```
POST /api/v1/transactions
  │
  ├── 1. Transaction Service saves record (status: PENDING)
  │
  └── 2. Publishes TransactionCreatedEvent → transactions.created
              │
              └── 3. Fraud Engine consumes event
                        │  Runs 5 fraud rules (Strategy Pattern)
                        │  Calculates risk score
                        │  Saves FraudDecisionRecord
                        │
                        └── 4. Publishes FraudDecisionEvent → fraud.decisions
                                    │
                          ┌─────────┴──────────┐
                          ▼                    ▼
              5a. Transaction Service    5b. Notification Service
                  updates status             creates Alert record
                  PENDING → APPROVED/        (acknowledged = false)
                  UNDER_REVIEW/BLOCKED
```

---

## Tech Stack

| Technology | Version | Why |
|---|---|---|
| **Java** | 21 | Virtual threads (Project Loom) for high-throughput servlet services |
| **Spring Boot** | 3.4.4 | Production-grade auto-configuration; integrates the whole stack |
| **Spring Cloud Gateway** | 2024.0.1 | Reactive single-ingress point; WebFlux event loop, no virtual threads |
| **Apache Kafka** | 3.9.0 | Durable, ordered, replayable event bus; fan-out to multiple consumers |
| **PostgreSQL** | 16 | Database-per-service pattern; each service owns its own schema |
| **Flyway** | 10.x | Versioned, immutable SQL migrations; schema changes are code-reviewed |
| **MapStruct** | 1.6.2 | Compile-time DTO mapping; no reflection, zero runtime cost |
| **Micrometer + Prometheus** | — | Custom fraud decision counters; `rate()` queries in Grafana |
| **Micrometer Tracing + Zipkin** | — | Distributed trace IDs correlate logs across all four services |
| **Testcontainers** | — | Real PostgreSQL and Kafka in integration tests; no mocks |
| **Lombok** | — | Eliminates boilerplate; stripped from fat JARs at build time |

---

## Fraud Detection Rules

The Fraud Engine applies the **Strategy Pattern**: each rule is an independent `@Component` implementing `FraudRule`. Adding a new rule requires zero changes to the engine.

| Rule | Trigger | Risk Points |
|---|---|---|
| `HighAmountRule` | Amount > £5,000 | 30 |
| `BlacklistRule` | Sender UUID in `blacklisted_accounts` table | 100 |
| `VelocityRule` | Sender made ≥ 5 transactions in the last hour | 50 |
| `UnusualCurrencyRule` | Currency outside 8 common codes | 20 |
| `SuspiciousIpRule` | IP in RFC 1918 private range | 25 |

**Score thresholds:**

| Total Score | Decision | Transaction Status |
|---|---|---|
| ≥ 80 | `BLOCKED` | `BLOCKED` |
| 40 – 79 | `REVIEW` | `UNDER_REVIEW` |
| < 40 | `APPROVED` | `APPROVED` |

---

## Quick Start

**Prerequisites:** Java 21, Maven 3.9+, Docker Desktop

```bash
# 1. Clone the repository
git clone https://github.com/kjmaster1/payguard.git
cd payguard

# 2. Start infrastructure (Kafka, PostgreSQL, Zipkin, Prometheus, Grafana)
docker compose up -d

# 3. Install the shared common module
mvn install -pl payguard-common -DskipTests

# 4. Start each service (four separate terminals)
mvn spring-boot:run -pl payguard-gateway
mvn spring-boot:run -pl payguard-transaction-service
mvn spring-boot:run -pl payguard-fraud-engine
mvn spring-boot:run -pl payguard-notification-service
```

**Create a transaction and watch the full pipeline run:**

```bash
# First, seed a test account in the database (via psql or any DB client):
# INSERT INTO accounts (id, owner_name, balance, created_at)
# VALUES ('a0000000-0000-0000-0000-000000000001', 'Alice', 10000.00, now());

# Submit a transaction through the gateway
curl -s -X POST http://localhost:8080/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{
    "senderId":    "a0000000-0000-0000-0000-000000000001",
    "receiverId":  "b0000000-0000-0000-0000-000000000002",
    "amount":      "6000.00",
    "currency":    "GBP",
    "senderIpAddress": "192.168.1.100"
  }' | jq .

# Wait ~1 second, then check the fraud decision
curl -s http://localhost:8080/api/v1/fraud/decisions/<transactionId> | jq .

# Check the alert created by the Notification Service
curl -s "http://localhost:8080/api/v1/alerts?decision=REVIEW" | jq .
```

The example above (£6,000 + private IP) scores 55 points → `REVIEW`.

---

## API Reference

All routes are accessible through the gateway on port **8080**.

### Transaction Service

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/transactions` | Submit a new payment transaction |
| `GET` | `/api/v1/transactions/{id}` | Retrieve a transaction by ID |
| `GET` | `/api/v1/accounts/{accountId}/transactions` | Paginated transaction history |

### Fraud Engine

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/fraud/decisions/{transactionId}` | Get fraud decision for a transaction |
| `GET` | `/api/v1/fraud/decisions` | Paginated list of all decisions |

### Notification Service

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/alerts` | List alerts (filterable by `?decision=BLOCKED&acknowledged=false`) |
| `GET` | `/api/v1/alerts/{id}` | Get a single alert |
| `PATCH` | `/api/v1/alerts/{id}/acknowledge` | Mark an alert as reviewed |

Swagger UI is available on each service's native port:
- Transaction Service: `http://localhost:8081/swagger-ui.html`
- Fraud Engine: `http://localhost:8082/swagger-ui.html`
- Notification Service: `http://localhost:8083/swagger-ui.html`

---

## Testing

```bash
# Run the full test suite (29 tests)
mvn test -pl payguard-transaction-service,payguard-fraud-engine,payguard-notification-service
```

| Module | Unit tests | Integration tests | Total |
|---|---|---|---|
| `payguard-transaction-service` | 7 | 4 | 11 |
| `payguard-fraud-engine` | 8 | 3 | 11 |
| `payguard-notification-service` | 4 | 3 | 7 |
| **Total** | **19** | **10** | **29** |

**Integration test approach:** Testcontainers starts real `postgres:16` and `confluentinc/cp-kafka:7.7.1` Docker containers for each test class. `@ServiceConnection` auto-wires the container URLs into Spring's configuration. No mocks, no embedded databases — tests run against the same stack used in production.

---

## Observability

| Tool | URL | Credentials |
|---|---|---|
| Grafana dashboards | `http://localhost:3000` | admin / payguard |
| Prometheus metrics | `http://localhost:9090` | — |
| Zipkin traces | `http://localhost:9411` | — |
| Kafka UI | `http://localhost:8090` | — |

The pre-provisioned **PayGuard — System Overview** Grafana dashboard shows:
- Fraud decision counters and rate by type (APPROVED / REVIEW / BLOCKED)
- HTTP request rate and error rate per service
- p95 response latency per service
- JVM heap memory and GC allocation rate

Every log line across all services includes a shared `traceId`. Paste any `traceId` from a log into Zipkin to see the complete request journey from gateway through all downstream services.

---

## Project Structure

```
payguard/
├── payguard-common/               # Shared Kafka event records and enums
├── payguard-gateway/              # Spring Cloud Gateway — single ingress point
├── payguard-transaction-service/  # Payment REST API, Kafka producer + consumer
├── payguard-fraud-engine/         # Rule engine, risk scoring, Kafka consumer + producer
├── payguard-notification-service/ # Alert management, Kafka consumer, REST query API
├── observability/
│   ├── prometheus/                # Prometheus scrape configuration
│   └── grafana/                   # Pre-provisioned datasource and dashboard
├── scripts/
│   └── init-databases.sql         # Creates transaction_db, fraud_db, notification_db
└── docker-compose.yml             # Full local dev stack
```

---

## Key Design Decisions

**Database-per-service** — each service has its own PostgreSQL database. Services share data through Kafka events, never through shared tables or direct API calls. This enforces loose coupling and allows each service to evolve its schema independently.

**Idempotent consumers** — every Kafka consumer checks whether it has already processed an event before writing to the database. The `UNIQUE` constraint on `transaction_id` is the hard guarantee; the pre-check is the fast path. This makes the system safe under Kafka's at-least-once delivery guarantee.

**`@RetryableTopic`** — failed consumer processing automatically retries with exponential backoff (1s → 2s → 4s) before routing to a Dead Letter Topic. Transient database failures do not drop events.

**No `@Transactional` on `@KafkaListener`** — the Kafka offset commit and the database transaction commit are intentionally kept separate. Combining them would create a window where a crash between commits causes either silent data loss or a duplicate insert. Instead, the listener delegates to a `@Transactional` service method.

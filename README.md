# Shopping assistant: study project

Hands-on project to study **orchestration with Temporal**, **Spring Modulith**, **hexagonal architecture** and **just-enough DDD**. It grows in phases into a WhatsApp shopping assistant with AI agents.

| Phase | Deliverable | Status |
|---|---|---|
| 1 | Purchase process with Temporal: reservation, human approval, payment, confirmation and compensation saga | ✅ this code |
| 2 | Customer conversation as a workflow + Spring AI agent with tools (Temporal Spring AI) | next |
| 3 | Domain events on Kafka (with outbox) | |
| 4 | WhatsApp channel (Cloud API, test number) replacing `LogMessagingChannel` | |
| 5 | ElevenLabs voice agent calling the API (webhook tools / custom LLM) | |
| 6 | Azure profile: Event Hubs (Kafka) via the emulator and optional deploy | |
| v2 | Apache Camel at the integration edges | deferred |

**Stack:** Java 25 · Spring Boot 4.2 · Spring Modulith 2.2 · Temporal Java SDK 1.39 · JPA/Flyway · Postgres (local) / H2 (tests).

---

## Running

Prerequisites: JDK 25+, Maven 3.9+ and Docker (to run the application; the tests do **not** need Docker).

```bash
# tests: domain, workflow (in-memory Temporal), integration (H2 + in-memory Temporal) and architecture
mvn test

# application: Spring Boot starts compose.yaml by itself (Postgres + Temporal dev server)
mvn spring-boot:run
```

- API: http://localhost:8080. Example calls are in [`requests.http`](requests.http).
- **Temporal Web UI: http://localhost:8233**. Open a `purchase-<id>` workflow and look at the event history: activities, the approval timer, the signal and the compensations.
- Module diagrams: after `mvn test`, see `target/spring-modulith-docs/`.

> For the Maven Wrapper: run `mvn -N wrapper:wrapper` once and then use `./mvnw`.

---

## The purchase flow

```
POST /orders ──► OrderService.place ──(tx: order + OrderPlaced event in the outbox)──► commit
                                                                         │
                                          @ApplicationModuleListener ◄───┘
                                                     │
                                                     ▼
                       Temporal: workflow "purchase-{orderId}"  (PurchaseWorkflowImpl)
                       ┌───────────────────────────────────────────────────────────┐
                       │ 1. reserveInventory ──failure──► cancel                   │
                       │      └─ compensation registered: releaseInventory          │
                       │ 2. total > R$ 1,000?  wait for decideApproval signal (24 h)│
                       │      rejected / expired ──► compensate + cancel           │
                       │ 3. charge ──declined──► compensate + cancel                │
                       │      └─ compensation registered: refund                    │
                       │ 4. confirm ──► OrderConfirmed event                        │
                       │ technical failure after retries ──► compensate (reverse)   │
                       └───────────────────────────────────────────────────────────┘
                                                     │
                       OrderConfirmed / OrderCancelled (orders module events)
                                                     ▼
                       notifications: MessagingChannel (log → WhatsApp in phase 4)
```

## Structure

```
dev.study.shopping
├── shared/            shared kernel (Money, HTTP errors)                  [OPEN module]
├── catalog/           CatalogApi, InventoryApi            ← public API
│   ├── domain/        Product, Reservation                ← plain Java
│   ├── application/   CatalogService + port/out
│   └── adapter/       in/web, out/persistence
├── payments/          PaymentsApi
│   ├── domain/        Payment
│   ├── application/   PaymentService + port/out (repository, gateway)
│   └── adapter/       out/gateway (fake), out/persistence
├── orders/            OrderConfirmed, OrderCancelled      ← public events
│   ├── domain/        Order (aggregate), OrderItem, ApprovalPolicy, OrderPlaced
│   ├── application/   port/in (use cases), port/out, OrderService, StartPurchaseProcess
│   │   └── process/   PurchaseWorkflow(+Impl), PurchaseActivities   ← orchestration (Temporal)
│   └── adapter/       in/web, out/persistence, out/catalog (ACL), temporal (activities + client)
└── notifications/
    ├── application/   OrderNotifications (listener) + port/out MessagingChannel
    └── adapter/       out/log
```

The decisions and the reasoning behind them are in [`docs/decisions.md`](docs/decisions.md). Context for coding agents is in [`CLAUDE.md`](CLAUDE.md).

## Tests and what each one teaches

| Test | What it shows |
|---|---|
| `ModularityTest` | Spring Modulith (`verify()`) + ArchUnit enforcing the hexagon rules. Also generates the module documentation |
| `OrderTest` | Pure domain: invariants, idempotent transitions, events |
| `CatalogServiceTest` | Application service tested with in-memory ports (no Spring, no database) |
| `PurchaseWorkflowTest` | Workflow with mocked activities and *time skipping* (24 h in milliseconds), compensation and retries |
| `PurchaseIntegrationTest` | End to end: Spring + H2/Flyway + Modulith outbox + in-memory Temporal |

---

## Exercises (before phase 2)

1. **Update instead of signal:** replace `decideApproval` with an `@UpdateMethod` plus an `@UpdateValidatorMethod` that rejects the decision if the workflow is not `AWAITING_APPROVAL`. The client then gets the error immediately.
2. **Workflow versioning:** with an order waiting for approval, add a new step (e.g. "fraud check" before payment) using `Workflow.getVersion`. Restart the application and watch the old order finish without breaking replay.
3. **Transient failure:** make `FakePaymentGateway` throw on the first 2 calls and watch the retries in the Web UI.
4. **Outbox resubmission:** stop Temporal (`docker compose stop temporal`), place an order and see the publication stay incomplete in the `event_publication` table. Start it again and resubmit (`IncompleteEventPublications`).
5. **Isolated module test:** write an `@ApplicationModuleTest` for `notifications`, using `Scenario` to publish an `OrderConfirmed` and verify the message is sent.

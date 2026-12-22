# Architecture decisions

Short decision records (ADR format). Each one states the context, the decision and its cost.

---

## ADR-001 · Modular monolith with Spring Modulith

**Context.** The domain has parts with different lifecycles (catalog, payments, orders, notifications), but a small team and a single deployment.

**Decision.** One deployable unit with modules verified by Spring Modulith. Every package below `dev.study.shopping` is a module. The public API is the module's root package, and everything else is internal. `ModularityTest` breaks the build if someone crosses a boundary or creates a cycle.

**Cost.** Discipline about what goes into the root package. In exchange, a module can become a service later without a rewrite: it already talks through an API or through events.

---

## ADR-002 · Hexagonal architecture inside each module

**Decision.** Each module has:

| Layer | Contents | May depend on |
|---|---|---|
| `domain` | Aggregates, value objects, events and rules. Plain Java | `shared` and the module's own public types |
| `application` | Use cases (inbound ports), outbound ports, services | `domain` |
| `adapter.in.*` | HTTP, listeners, activities (the world calling the application) | `application` |
| `adapter.out.*` | JPA, gateway, Temporal client (the application calling the world) | `application` (implements the ports) |

Two ArchUnit tests in `ModularityTest` enforce that the domain does not import Spring, JPA or Temporal, and that the application does not import adapters.

**Cost.** Persistence uses JPA entities separate from the domain, with manual mapping. It is more code, but the domain can be tested without a database (see `OrderTest` and `CatalogServiceTest`).

---

## ADR-003 · Where Temporal fits in the hexagon (pragmatic decision)

**Context.** The Temporal workflow *is* the orchestration of the "purchase" use case. At the same time, it uses the Temporal API (`Workflow.await`, `Saga`, activity stubs).

**Decision.**
- `PurchaseWorkflow` and `PurchaseWorkflowImpl` live in `orders.application.process`. The application layer accepts a dependency on Temporal, just as it accepts `@Transactional` and `ApplicationEventPublisher`. We do not build our own "workflow engine" abstraction.
- `PurchaseActivities` (the interface) also lives in the application and acts as the **outbound port of the process**.
- `PurchaseActivitiesImpl` (the real calls to inventory, payments and orders) and `TemporalPurchaseProcess` (the client that starts the workflow and sends signals) live in `orders.adapter.temporal`.
- The rest of the application talks to the process through the `PurchaseProcess` port and does not know Temporal exists.

**Alternative considered.** Putting the workflow in the adapter. It would be "purer", but it would hide the process rules (step order, approval, compensations) inside infrastructure.

---

## ADR-004 · Communication between modules

**Decision.**
- **Synchronous, through the module API:** when the caller needs the answer now. The activities call `InventoryApi` and `PaymentsApi`. The orders module reads the catalog through its own port (`ProductCatalog`), whose adapter is a small *anti-corruption layer*.
- **Asynchronous, through events:** for side effects. `OrderConfirmed` and `OrderCancelled` are consumed by the notifications module with `@ApplicationModuleListener`. The orders module does not know who listens.

**Why is the workflow started by an event?** See the Javadoc of `StartPurchaseProcess`. The `OrderPlaced` event is stored in the same transaction as the order (Spring Modulith outbox) and starts the workflow only after the commit. The workflow id is derived from the order id, so resubmitting the event does not duplicate the process.

---

## ADR-005 · Idempotency in every activity

**Context.** Temporal retries failed activities (up to 5 attempts, with exponential backoff).

**Decision.** Every operation called by an activity is idempotent per `orderId`:
- The inventory reservation and the payment use the order id as primary key.
- `Order` status transitions ignore a transition that has already happened.

Business rule violations (`IllegalStateException`, `IllegalArgumentException`) are marked as *non-retryable*. Expected refusals (stock, card) are not exceptions: they are a `StepResult` with `success = false`.

---

## ADR-006 · Just enough DDD

**Decision.** We use aggregates, value objects and domain events where there are rules (`Order`, `Product`, `Reservation`, `Payment`, `Money`). We do not use generic repositories, specifications or domain services without a need. Ids are value objects inside the domain and `String` in the APIs between modules, so that modules are not coupled to each other's internal types.

---

## ADR-007 · Language

**Decision.** Code, identifiers, database schema, comments and technical documentation are in **English**. Customer-facing text (messages sent to the customer, product names in the seed data) is in **Portuguese (pt-BR)**, because the customers are Brazilian.

---

## ADR-008 · Java 25 (LTS)

**Context.** Spring Initializr also offers Java 27, but it is a non-LTS release with about six months of updates, and libraries that generate bytecode at runtime (Mockito, Hibernate, the Temporal SDK) tend to lag behind new class-file versions.

**Decision.** Target Java 25, the current LTS, which is what client environments are most likely to run. No preview features.

**Cost.** Features that are only final in 26 or 27 are not available. Revisit at the next LTS.

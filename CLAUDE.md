# CLAUDE.md: project context for coding agents

> Read this whole file before changing code. It describes the project goal, the architecture rules (enforced by tests), the conventions and the roadmap.
> For other agents, copy or symlink this file as `AGENTS.md`.

---

## 1. Goal

A **study project** that simulates the real product the author will work on from 2027-01-04, as a **Java specialist in agent integration and orchestration**.

The real product (partial context) involves **product purchases** and **WhatsApp customer service**, with:
- the **Spring** ecosystem;
- **Temporal** for workflows and to keep the customer's conversation state;
- **ElevenLabs** (voice agents);
- **Kafka**;
- **Azure**.

This repository rebuilds that scenario in phases, to practise **Temporal, Spring Modulith, hexagonal architecture, pragmatic DDD and Spring AI**. Didactic quality matters: code must be clear, with comments wherever a decision is not obvious.

### Language policy

- **English** for everything committed to the repository: code, identifiers, packages, database schema, comments, Javadoc, commit messages and technical documentation.
- **Portuguese (pt-BR)** only for **customer-facing text**: messages sent to customers (`OrderNotifications`, and the WhatsApp and AI agent replies in later phases) and product names in seed data.
- The author may talk to you in Portuguese. Answer in the language they use, but keep the repository in English.

---

## 2. Stack and versions

| Item | Version | Notes |
|---|---|---|
| Java | 25 (LTS) | Records, pattern matching, virtual threads, Scoped Values. Do not use preview features |
| Spring Boot | 4.2.0 | Modular starters: `spring-boot-starter-webmvc`, `spring-boot-starter-flyway` etc. Jackson 3 on the web layer |
| Spring Modulith | 2.2.0 | `spring-modulith-starter-core`, `-starter-jdbc` (event publication registry), `-actuator`, `-starter-test`, `-docs` |
| Temporal Java SDK | 1.39.0 | `temporal-spring-boot-starter`. Tests with `temporal-testing` |
| Persistence | JPA + Flyway | Postgres 17 locally (via `compose.yaml`), H2 in tests |
| Spring AI | 2.1.x | **From phase 2 on** (not yet in `pom.xml`) |

> **Build status:** the project was written without access to Maven Central. The main code was checked against API stubs, but **`mvn test` has not been run for real yet**. If something does not compile, the most likely cause is an API or artifact-name difference in the versions above. Check the documentation (Context7 or the official site) before changing the architecture.

---

## 3. Commands

```bash
mvn test                              # everything: architecture, domain, workflow (in-memory Temporal), integration (H2 + in-memory Temporal)
mvn -Dtest=ModularityTest test        # architecture rules only (fast)
mvn spring-boot:run                   # starts Postgres + Temporal via compose.yaml (needs Docker)
```

- API: `http://localhost:8080`. Example calls in `requests.http`.
- Temporal Web UI: `http://localhost:8233`. Workflows are named `purchase-{orderId}`.
- Module diagrams: `target/spring-modulith-docs/` after `mvn test`.

**Run `mvn test` after every change.** `ModularityTest` is the guardian of the architecture.

---

## 4. Architecture: mandatory rules

### 4.1 Modules (Spring Modulith)

Every package directly below `dev.study.shopping` is a module:

| Module | Responsibility | Public API (root package) |
|---|---|---|
| `shared` | Shared kernel: `Money`, `NotFoundException`, HTTP error handling | **OPEN** module (everything is accessible). Keep it small |
| `catalog` | Products and inventory reservations | `CatalogApi`, `InventoryApi`, `ProductSummary` |
| `payments` | Charge and refund (the gateway is an outbound port) | `PaymentsApi` |
| `orders` | `Order` aggregate and the purchase process (Temporal) | Events `OrderConfirmed`, `OrderCancelled` |
| `notifications` | Tell the customer (log today, WhatsApp in phase 4) | (none: it only consumes events) |

**Rules:**
1. Another module may only use types from a module's **root package**. Sub-packages are internal.
2. No cyclic dependencies between modules.
3. **Synchronous** (call the module API) when the caller needs the answer now. **Event** (`@ApplicationModuleListener`) for side effects.
4. Events published for other modules live in the root package. Internal events live in `domain`.
5. A new module needs a `package-info.java` with `@ApplicationModule(displayName = ...)`.

### 4.2 Hexagonal inside each module

```
<module>/
├── (root)        module public API: interfaces and records. For service modules, the API is the inbound port
├── domain/       aggregates, value objects, events, rules. PLAIN JAVA
├── application/  use cases (port/in), outbound ports (port/out), services, listeners
└── adapter/
    ├── in/<tech>/   the world calling the application: web, messaging listeners
    ├── out/<tech>/  the application calling the world: persistence, gateway, catalog (ACL)
    └── temporal/    activities (inbound) + Temporal client (outbound)
```

**Enforced by ArchUnit (`ModularityTest`):**
- `..domain..` does **not** depend on `org.springframework..`, `jakarta.persistence..` or `io.temporal..`.
- `..application..` does **not** depend on `..adapter..`.

**Allowed in the application layer (pragmatic decision, ADR-003 and ADR-006):** `@Service`, `@Transactional`, `ApplicationEventPublisher`, `@ApplicationModuleListener`, `@ConfigurationProperties`, and the Temporal API **only** in `application.process` (workflows).

### 4.3 Temporal

- **Workflows** live in `<module>/application/process/`. The interface (`@WorkflowInterface`), the implementation (`@WorkflowImpl(taskQueues = ...)`) and the activities interface (`@ActivityInterface`) sit together.
- **Activity implementations** live in `<module>/adapter/temporal/`, with `@Component` + `@ActivityImpl(taskQueues = ...)`. They are the only place that calls other modules from within the process.
- **Workflow determinism:** no `Instant.now()`, `UUID.randomUUID()`, `Thread.sleep()`, I/O, database, HTTP, regular loggers or collections with non-deterministic ordering. Use `Workflow.currentTimeMillis()`, `Workflow.randomUUID()`, `Workflow.sleep()`, `Workflow.await()`, `Workflow.getLogger()` and activities.
- **Idempotency:** every activity may be retried. Use the business id as key (reservation and payment use `orderId` as PK, and `Order` transitions ignore repetitions).
- **Business result ≠ exception:** an expected refusal comes back as `StepResult(false, reason)`. Exceptions are for technical failures (which are retried). `IllegalStateException` and `IllegalArgumentException` are configured as non-retryable.
- **Small payloads:** pass ids to workflows and activities, not large objects. The data stays in the database.
- **Workflow id = business id** (`purchase-{orderId}`), so that starting is idempotent.
- **Starting a workflow:** never inside the use case transaction. Publish a domain event and start the workflow in an `@ApplicationModuleListener` (Modulith outbox). See `StartPurchaseProcess`.
- **Changing a workflow already in production:** use `Workflow.getVersion(...)` so that replay of running executions does not break.
- **Workflow tests:** `TestWorkflowEnvironment` with mocked activities (`mock(X.class, withSettings().withoutAnnotations())`). Stub **every** activity method that returns a value: a `null` breaks the workflow, and Temporal keeps retrying the task.

### 4.4 Persistence

- JPA entities live in `adapter/out/persistence`, separate from the domain, with manual mapping in the `*PersistenceAdapter`. Entity classes and Spring Data repositories are **package-private**.
- Schema **only through Flyway** (`src/main/resources/db/migration/V{n}__{module_or_subject}.sql`) and `ddl-auto: validate`. SQL must work on **both Postgres and H2**. Avoid reserved words as table names (hence `orders`, not `order`).
- Use `@Version` on aggregates with concurrent writes (e.g. `product`, `orders`).
- **Short transactions:** no remote calls (Temporal, LLM, HTTP) inside a transaction. Use `@Transactional(propagation = NOT_SUPPORTED)` when a method only reads and then calls something remote (see `OrderService.decide`).
- The Modulith event table is created by `spring.modulith.events.jdbc.schema-initialization.enabled=true`.

### 4.5 Just enough DDD

- Aggregates protect their own invariants and expose behaviour (`order.confirm()`), not setters.
- Value objects are `record`s with validation in the compact constructor (`Money`, `OrderId`).
- Ids are value objects **inside** the domain and `String` in the APIs between modules.
- Domain events are recorded in the aggregate (`pullEvents()`) and published by the service after saving.
- No "just in case" abstractions (generic repositories, specifications, empty domain services).

---

## 5. Code conventions

- **Constructor** injection; no field `@Autowired` and **no Lombok**.
- Classes are **package-private** by default. `public` only for the module API, ports and whatever the framework requires.
- Use cases: an interface in `application/port/in/*UseCase.java`, with commands and views as nested records.
- HTTP errors as `ProblemDetail` (RFC 9457), centralised in `shared/web/GlobalErrorHandler`: `NotFoundException` → 404, `IllegalArgumentException` → 400, `IllegalStateException` → 409.
- Input validation with Bean Validation on the controller request records.
- Configuration through `@ConfigurationProperties` records (the app has `@ConfigurationPropertiesScan`).
- Logging: SLF4J in services and adapters, `Workflow.getLogger` in workflows.
- Every new architecture decision gets an entry in `docs/decisions.md` (short ADR: context, decision, cost).

---

## 6. Domain glossary

| Term | Meaning |
|---|---|
| Order | A customer's purchase intent. Status: `CREATED → INVENTORY_RESERVED → (AWAITING_APPROVAL) → PAID → CONFIRMED`, or `CANCELLED` with a reason |
| Reservation | Stock set aside for an order (one per order). `ACTIVE` or `RELEASED` |
| Approval policy | Orders above `orders.approval.limit` (R$ 1,000) wait for a human decision for up to `orders.approval.timeout` (24 h) |
| Purchase process | The `PurchaseWorkflow`: reserve → (approve) → charge → confirm, with a compensation saga |
| Compensation | Undoing a completed step (release the reservation, refund the payment), in reverse order |
| Customer | Identified by `customerId`. In the WhatsApp phase, it is the phone number or the user id in the channel |
| Cancellation reasons | `INSUFFICIENT_STOCK: <sku>`, `PRODUCT_NOT_FOUND: <sku>`, `APPROVAL_EXPIRED`, `REJECTED_BY:<approver>`, `CARD_LIMIT_EXCEEDED`, `TECHNICAL_ERROR` |

Seed data (migration `V4`):
- `SKU-COFFEE-MAKER`, R$ 450: confirmed right away.
- `SKU-TV`, R$ 3,200: needs approval.
- `SKU-LAPTOP`, R$ 7,500: the fake card declines it.
- `SKU-BOOK`, R$ 80 with 1 unit: insufficient stock.

---

## 7. Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Purchase process with Temporal + Modulith + hexagonal | ✅ done (real build still to be validated) |
| 2 | Customer conversation as a workflow + Spring AI agent | next |
| 3 | Domain events on Kafka | |
| 4 | WhatsApp channel (Cloud API) | |
| 5 | ElevenLabs voice agent | |
| 6 | Azure profile (Event Hubs, optional deploy) | |
| v2 | Apache Camel at the integration edges | deferred |

### Phase 2: conversation as a workflow + AI agent

**Goal:** each customer has a durable conversation workflow that keeps the history, receives new messages and uses a Spring AI agent that talks and calls system tools.

**Suggested design:**
- **New `conversations` module.** A conversation is a different context from an order.
- **`ConversationWorkflow`:** id `conversation-{customerId}`, one per customer.
  - New messages arrive through an `@UpdateMethod` (returns the agent reply) or an `@SignalMethod` (if the reply is sent asynchronously).
  - The history lives in the workflow state.
  - `continueAsNew` after N turns, carrying a summary, to stay within the history limit.
  - An inactivity timer closes the conversation.
- **Agent:** Spring AI `ChatClient` with tools that call the modules' public APIs: `CatalogApi.list/find`, get order, place order.
  - `customerId` comes from the context (`ToolContext`), **never** from LLM-generated arguments.
  - Placing an order goes through the orders use case, which starts the existing `PurchaseWorkflow`.
  - Agent replies to the customer are in Portuguese (customer-facing text).
- **Temporal + Spring AI integration.** There is an official integration (`docs.temporal.io/develop/java/integrations/spring-ai`, Public Preview): model calls become activities and tools can be activities.
  - **Check Spring Boot 4 and Spring AI 2.x compatibility before using it.** The documentation listed Spring Boot 3.x and Spring AI 1.1 as minimums.
  - **Plan B:** without the integration, create a `ReplyToMessage` activity that calls the `ChatClient` and returns text and tool calls, with the workflow orchestrating.
  - Known limitations of the integration: no streaming. The docs recommend turning off provider retries (`spring.ai.openai.chat.max-retries=0`), because Temporal does the retrying.
- **Model:** OpenAI or Anthropic via a Spring AI starter. Optionally through a LiteLLM gateway (`spring.ai.openai.base-url`).
- **Tests:**
  - Workflow with mocked activities (fixed LLM reply).
  - Integration with a fake `ChatModel`.
  - Separate evals for reply quality.

**Acceptance criteria:**
1. `POST /conversations/{customerId}/messages` responds with the agent's text.
2. "Quero uma cafeteira" makes the agent query the catalog and, after the customer confirms, place the order. The `PurchaseWorkflow` runs.
3. Restarting the application mid-conversation does not lose the history.
4. `ModularityTest` passes, with `conversations` depending only on public APIs.

### Phase 3: Kafka
- Externalise `OrderConfirmed` and `OrderCancelled` with Spring Modulith's `@Externalized` (`spring-modulith-events-kafka`), keyed by `orderId`.
- Local Kafka in `compose.yaml` (KRaft mode) and Testcontainers in the Kafka integration tests.
- Idempotent consumer and dead letter topic.

### Phase 4: WhatsApp
- Webhook `POST /webhooks/whatsapp` (token verification on `GET` + `X-Hub-Signature-256` signature check).
- The incoming message becomes an update or signal on the `ConversationWorkflow`.
- New `MessagingChannel` adapter (in `notifications`) that calls the Cloud API.
- Respect the 24 h customer service window (outside it, templates only).
- Develop with Meta's test number and a tunnel (ngrok or cloudflared).

### Phase 5: ElevenLabs
- Voice agent on ElevenLabs with **webhook tools** pointing at the API, or a **Custom LLM** pointing at an OpenAI-compatible endpoint exposed by the backend.

### Phase 6: Azure
- `azure` profile: Spring Cloud Azure 7.x (the line for Boot 4).
- Kafka replaced by the **Azure Event Hubs emulator** (Kafka endpoint: producer and consumer only).
- Managed Identity and Key Vault in the real deployment (Container Apps), which is optional and short-lived because of cost.

### v2: Apache Camel (deferred)
- Camel at the **edges**: receive webhooks, normalise messages, bridge to Kafka/Event Hubs and legacy systems.
- **Temporal stays the owner of the process and of compensations.** Do not use Camel's Saga EIP in the same flow, to avoid two orchestrators.

---

## 8. Do NOT

- Put Spring, JPA or Temporal in `domain`.
- Make a module use classes from another module's sub-packages (e.g. `catalog.application...` from `orders`).
- Call an LLM, Temporal or HTTP inside `@Transactional`.
- Start a workflow inside the transaction that writes the data.
- Write non-deterministic code in a workflow.
- Write an activity that is not idempotent.
- Trust LLM-generated arguments for identity or authorization.
- Change the schema without a Flyway migration.
- Disable or "tweak" `ModularityTest` to make the build pass. If a rule gets in the way, record the discussion in `docs/decisions.md` and ask the author.
- Write repository content in Portuguese (except customer-facing text; see the language policy).

---

## 9. References

For library documentation, check **Context7** first (e.g. `ctx7 docs <library> "<topic>"`), asking for the version in the table in section 2. When in doubt, the official documentation below beats the model's memory.

**Temporal**
- Spring Boot integration (Java): https://docs.temporal.io/develop/java/integrations/spring-boot-integration
- Spring AI integration (Java, Public Preview): https://docs.temporal.io/develop/java/integrations/spring-ai
- Java SDK testing: https://docs.temporal.io/develop/java/testing-suite
- Workflow versioning: https://docs.temporal.io/develop/java/versioning
- Official samples: https://github.com/temporalio/samples-java

**Spring**
- Spring Modulith 2.2: https://docs.spring.io/spring-modulith/reference/2.2/
- Spring Boot 4 (migration guide and starters): https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide
- Spring AI: https://docs.spring.io/spring-ai/reference/
- Spring Cloud Azure: https://learn.microsoft.com/azure/developer/java/spring-framework/

**Channels and integrations (phases 4 to 6 and v2)**
- WhatsApp Cloud API: https://developers.facebook.com/docs/whatsapp/cloud-api
- ElevenLabs (agents, tools, custom LLM): https://elevenlabs.io/docs
- LiteLLM (gateway): https://docs.litellm.ai
- Apache Camel Saga EIP (for comparison in v2): https://camel.apache.org/components/next/eips/saga-eip.html

**Repository documents**
- `README.md`: overview, flow, structure, exercises.
- `docs/decisions.md`: ADR-001 to ADR-008 (read before proposing a structural change).
- `requests.http`: example calls.

# Integration Patterns Compared: Context

Source of truth for articles, talks and examples built from this repository, written from a solution
architect's point of view. Section 1 is the decision framework: drivers, coupling, trade-offs, topologies,
defaults by boundary, failure modes, anti-patterns, reference architectures and ADRs. Sections 2 to 7 are the
protocol and pattern catalog, grouped by interaction style. Sections 8 and 9 summarize everything in a
comparison table and a decision guide.

## 0. Article brief

Use this section when writing articles, slides or posts from this file.

### Goal

Help solution architects and senior engineers make and justify integration design decisions: which style for
which interaction, which topology for the landscape, and which trade-offs they accept, instead of defaulting to
one protocol everywhere. The core message: **there is no best protocol, only the best fit for a given
interaction** (latency, coupling, direction, delivery guarantees, consumers and team skills).

### Audience

Senior developers, tech leads and solution architects working on microservices, cloud-native platforms,
enterprise integration, IoT or AI-enabled systems. Skip basics (what HTTP is); focus on trade-offs and failure
modes.

### Key messages

1. Classify the interaction first: synchronous request/response, real-time push, asynchronous messaging, data
   integration, or AI/agent integration. The category narrows the choice more than any feature list.
2. Synchronous calls couple availability and latency. Asynchronous messaging decouples time but brings eventual
   consistency, idempotency and ordering concerns.
3. Contracts matter more than transport: OpenAPI, Protobuf, GraphQL SDL, AsyncAPI, CloudEvents and schema
   registries are what keep integrations evolvable.
4. Reliability comes from patterns, not protocols: outbox, idempotent consumers, DLQs, retries with backoff,
   timeouts, circuit breakers and sagas.
5. Real architectures combine several styles (REST at the edge, gRPC inside, Kafka for events, SSE/WebSockets
   for UI, webhooks for partners, MCP for AI agents).
6. Architecture decisions are about coupling (temporal, location, format, semantic, platform, deployment),
   consistency and failure modes; protocols are the consequence, documented in ADRs.
7. Modern options worth highlighting: Connect RPC, GraphQL Federation, SSE for LLM streaming, Kafka KRaft and
   share groups, NATS JetStream, CDC with Debezium, MCP and A2A.

### Possible angles (one per platform/article)

- Architect's playbook: how to choose integration styles from quality attributes and coupling (section 1).
- Orchestration vs choreography, commands vs events: designing distributed workflows (sections 1.4 and 1.10).
- Integration topologies: point-to-point, ESB, API-led, event mesh, service mesh (section 1.5).
- Integration anti-patterns and how to escape them (sections 1.8 and 1.9).

- Decision guide: "Which integration style for which job" (sections 1, 8 and 9).
- Deep dive: sync vs async trade-offs with failure scenarios (sections 1.4, 1.8, 2 and 4).
- Real-time on the web: WebSockets vs SSE vs WebTransport vs long polling (section 3).
- Reliability patterns across protocols: outbox, idempotency, DLQ, sagas (sections 1.7 and 7).
- Integration in the AI era: MCP and A2A next to REST, gRPC and events (section 6).
- Legacy modernization: wrapping SOAP and batch files, strangler fig with CDC (sections 1.11, 2.4 and 5).

### Writing rules

- Every claim must be checkable against the official spec or project docs (see Sources). No invented
  benchmarks or statistics; if a number is used, cite it.
- Code examples: Java 25 + Spring Boot, Python 3.12+ + FastAPI, or TypeScript, consistent with the repo.
- Embed at least one diagram (Mermaid or PlantUML rendered to PNG) and a banner image per article.
- Keep examples domain-neutral and varied (e-commerce, SaaS, IoT, media, logistics, finance, healthcare). Do not
  narrow the focus to a single industry such as banking unless explicitly requested.
- No em dashes, no AI-assistance statements, no employer names.
- Link back to this repository: <https://github.com/wallaceespindola/integration-patterns-compared>

### Terminology

| Term          | Meaning                                                                                  |
| ------------- | ---------------------------------------------------------------------------------------- |
| At-least-once | Message may be delivered more than once; consumers must be idempotent                    |
| Backpressure  | Mechanism for a slow consumer to signal a fast producer to slow down                     |
| BFF           | Backend-for-Frontend: an API layer tailored to one client type                           |
| CDC           | Change Data Capture: streaming database changes from the transaction log                 |
| DLQ           | Dead-letter queue: where messages go after repeated processing failures                  |
| EIP           | Enterprise Integration Patterns (Hohpe and Woolf): canonical messaging pattern catalog   |
| Idempotency   | Processing the same request or message twice has the same effect as once                 |
| Outbox        | Writing events to a table in the same transaction as business data, then publishing them |
| Saga          | Sequence of local transactions with compensating actions instead of a distributed lock   |
| QoS           | Quality of Service: delivery guarantee level (MQTT 0, 1, 2)                              |

### Sources

- REST: Roy Fielding's dissertation (2000); OpenAPI Specification (spec.openapis.org); RFC 9457 Problem Details
- gRPC: grpc.io; Protocol Buffers (protobuf.dev); Connect RPC (connectrpc.com); Buf (buf.build)
- GraphQL: GraphQL specification (spec.graphql.org); GraphQL Federation (graphql.org)
- SOAP: W3C SOAP 1.2 Recommendation; WS-Security (OASIS)
- JSON-RPC: jsonrpc.org/specification; OpenRPC (open-rpc.org)
- WebSockets: RFC 6455; SSE: WHATWG HTML Living Standard (Server-sent events); WebTransport: W3C / IETF drafts
- Webhooks: Standard Webhooks (standardwebhooks.com); CloudEvents (cloudevents.io)
- Messaging: AMQP 1.0 (OASIS); RabbitMQ docs; Apache Kafka docs; MQTT 5.0 (OASIS); NATS docs (docs.nats.io)
- Contracts: AsyncAPI (asyncapi.com); JSON Schema (json-schema.org)
- CDC: Debezium docs (debezium.io)
- AI: Model Context Protocol (modelcontextprotocol.io); A2A Protocol (a2a-protocol.org)
- Patterns: Enterprise Integration Patterns (enterpriseintegrationpatterns.com); microservices.io (outbox, saga)

---

## 1. Architect's decision framework

The protocol catalog (sections 2 to 6) answers "what can I use". This section answers "what should I choose, and
why", from a solution architect's point of view. Choosing an integration style is a trade-off between coupling,
consistency, latency, operability and cost, made per interaction, not once per system.

### 1.1 Start from the interaction, not the technology

Answer these questions for every integration before naming a protocol:

| Question                                                                  | Why it matters                                                                |
| ------------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| Who is the consumer: browser, mobile, partner, service, device, AI agent? | Drives browser support, security model, contract style and SLAs               |
| Does the caller need the answer to continue?                              | Yes: synchronous. No: asynchronous                                            |
| Is it a query, a command or an event?                                     | Queries fit request/response; commands fit queues; events fit pub/sub or logs |
| How many consumers, now and in two years?                                 | One: point-to-point. Many or unknown: pub/sub or event streaming              |
| Which consistency does the business accept?                               | Strong consistency forces sync calls or a shared transaction boundary         |
| Must order be preserved? Per what key?                                    | Drives partitioning strategy and broker choice                                |
| What volume, payload size and latency budget?                             | Drives binary vs text, streaming vs batch                                     |
| Which trust boundary is crossed?                                          | Internal, cross-domain, partner or public: different security and governance  |
| Who owns the contract and how will it evolve?                             | Drives contract-first tooling, versioning and schema registry                 |
| What can the team operate at 3am?                                         | A broker you cannot run is worse than a simpler synchronous design            |

### 1.2 Quality attributes and what they favor

| Driver                         | Favors                                                              | Be careful with                                      |
| ------------------------------ | ------------------------------------------------------------------- | ---------------------------------------------------- |
| Low latency                    | gRPC, WebSockets, NATS, in-region calls                             | Long synchronous chains, chatty REST                 |
| High availability / resilience | Async messaging, event streaming, caching, bulkheads                | Deep sync call graphs (availability multiplies)      |
| Scalability / load leveling    | Queues, partitioned logs, stateless HTTP                            | Stateful connections without a backplane             |
| Loose coupling / team autonomy | Events, published contracts, consumer-driven contracts              | Shared database, shared libraries with models        |
| Strong consistency             | Synchronous calls inside one bounded context, single DB transaction | Sagas or events where the business cannot accept lag |
| Auditability / replay          | Event streaming, event sourcing, immutable files                    | Queues that delete on consume                        |
| Interoperability / reach       | REST + OpenAPI, webhooks, CloudEvents                               | Language-specific RPC (tRPC), proprietary SDKs       |
| Developer speed                | REST, tRPC, GraphQL, managed brokers                                | Self-hosted infrastructure the team cannot run       |
| Cost efficiency at scale       | Binary protocols, batching, compression, batch transfer             | Per-request pricing on very high-volume paths        |
| Security and compliance        | mTLS, OAuth2/OIDC, signed messages, data minimization               | Broad topics exposing sensitive fields to all        |

Availability multiplies across synchronous chains: if a request depends on five services at 99.9% each, the
chain's ceiling is about 99.5%. Asynchronous boundaries break the multiplication.

### 1.3 Coupling dimensions

"Loosely coupled" is not one property. Evaluate each dimension separately:

| Coupling   | Meaning                                        | Tight                               | Loose                                        |
| ---------- | ---------------------------------------------- | ----------------------------------- | -------------------------------------------- |
| Temporal   | Both sides must be up at the same time         | REST, gRPC, SOAP                    | Queues, event streams, batch files           |
| Location   | Caller must know where the callee lives        | Point-to-point URLs                 | Broker topics, service discovery, mesh       |
| Format     | Both sides depend on the same schema           | Shared DB tables, CDC on raw tables | Published contracts with compatibility rules |
| Semantic   | Caller knows what the callee will do           | Commands, RPC                       | Events ("this happened")                     |
| Platform   | Both sides must use the same language or stack | tRPC, Java RMI, JMS clients         | HTTP, AMQP 1.0, MQTT, Protobuf               |
| Deployment | Changes must ship together                     | Shared libraries, tRPC monorepo     | Versioned contracts, tolerant readers        |

### 1.4 Core trade-offs

**Synchronous vs asynchronous.** Use synchronous calls when the user is waiting for the answer and the callee is
fast and reliable (queries, validations). Use asynchronous messaging when the work can finish later, must survive
outages, or fans out to several consumers. A common hybrid: accept the request synchronously (`202 Accepted`),
process asynchronously, notify via webhook, SSE or polling a status resource.

**Queries, commands and events.** A query asks for data and changes nothing. A command asks a specific receiver to
do something and can be rejected. An event states a fact that already happened, and the publisher does not know
or care who reacts. Mixing them up is a frequent design smell: a "PleaseSendEmail" event is a command in disguise.

**Event styles.** Event notification (thin: "Order 42 changed", consumers call back for details); event-carried
state transfer (fat: the event carries the data, consumers keep local copies); event sourcing (the log of events
is the system of record). Thin events keep payloads small but bring callbacks and coupling back; fat events
decouple but spread data and schema further. Separate internal domain events from published integration events.

**Orchestration vs choreography.** Orchestration uses a central coordinator (workflow engine, saga orchestrator)
that tells services what to do: clear flow, easy to monitor, single place for compensation, but a central
component to own. Choreography lets services react to each other's events: highly decoupled, but the end-to-end
flow is implicit and hard to trace. Guideline: choreography within simple flows and across domains for
notifications; orchestration for long-running business processes with compensation and SLAs (Temporal, Camunda,
AWS Step Functions).

**Push vs pull.** Push (webhooks, SSE, WebSockets, broker push) minimizes latency but needs backpressure and
reachable consumers. Pull (polling, Kafka consumers, batch) lets consumers control the pace and is easier to scale
and secure. Kafka and SQS are pull-based for a reason.

**Strong vs eventual consistency.** Distributed transactions (2PC, XA) are rarely worth their availability cost
across services. Prefer local transactions plus the transactional outbox, sagas with compensating actions, and
read models that tolerate lag. Make the lag explicit in the UX ("processing", "pending").

**Delivery semantics.** At-most-once loses messages; at-least-once duplicates them; exactly-once exists only
within bounded scopes (for example Kafka transactions between Kafka topics). Design for at-least-once plus
idempotent consumers: dedupe keys, idempotency keys on APIs, upserts, natural idempotency.

**Ordering.** Global order does not scale. Pick the entity whose order matters (order ID, account ID, device ID),
partition by it, and accept no ordering across entities. Out-of-order handling: version numbers, last-write-wins
with timestamps, or a resequencer.

**Contract-first vs code-first.** Contract-first (OpenAPI, Protobuf, AsyncAPI written and reviewed before code)
suits public, partner and cross-team APIs. Code-first is acceptable inside a single team. Either way, enforce
backward compatibility in CI (Buf breaking checks, OpenAPI diff, schema registry compatibility modes) and use
consumer-driven contract tests (Pact, Spring Cloud Contract) where consumers are known.

**Versioning.** Prefer additive, backward-compatible evolution and tolerant readers. Version only on breaking
changes: URI or header versions for REST, new package or service for Protobuf, field deprecation for GraphQL, new
event type or schema version for events. Publish a deprecation policy with dates.

**Smart endpoints, dumb pipes vs ESB.** Keep business logic in services, not in the integration middleware.
Brokers and gateways route, secure and observe; they should not transform business rules. A central ESB with
business logic becomes a bottleneck team and a single point of change.

**Build, buy or assemble.** Custom code with frameworks (Spring Integration, Apache Camel) gives control; iPaaS
(MuleSoft, Boomi, Azure Logic Apps, Workato) speeds SaaS-to-SaaS connectivity but adds licensing and lock-in;
managed cloud services (EventBridge, Pub/Sub, Event Grid, Service Bus) cut operations but tie you to a provider.
Choose by number of connectors, change rate and team skills.

**Managed vs self-hosted infrastructure.** Self-hosting Kafka, RabbitMQ or an MQTT broker is a product in itself
(upgrades, capacity, security, DR). Default to managed offerings unless cost at scale, data residency or
latency justifies running it yourself.

**Contract gates in CI.** These commands turn the compatibility rules above into failing builds:

```bash
buf breaking --against '.git#branch=main'
```

```bash
oasdiff breaking --fail-on ERR base/orders.openapi.yaml examples/contracts/orders.openapi.yaml
```

```bash
pact-broker can-i-deploy --pacticipant shipping-consumer --version "$GIT_SHA" --to-environment production
```

`buf breaking` compares Protobuf files with the main branch ([Buf docs](https://buf.build/docs/breaking/)).
`oasdiff breaking --fail-on ERR` exits with code 1 on a breaking OpenAPI change
([oasdiff](https://github.com/oasdiff/oasdiff/blob/main/docs/BREAKING-CHANGES.md)). Pact's `can-i-deploy` checks
that the version about to deploy is compatible with the versions of the other apps in the target environment
([Pact docs](https://docs.pact.io/pact_broker/can_i_deploy)). In Confluent Schema Registry, `BACKWARD` (the default)
means consumers using the new schema can read data written with the last schema, so consumers upgrade before
producers ([Confluent docs](https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html)).
Spectral ([stoplightio/spectral](https://github.com/stoplightio/spectral)) lints OpenAPI and AsyncAPI documents.

### 1.5 Integration topologies

| Topology                    | Description                                                                  | Fits                                                 | Risks                                           |
| --------------------------- | ---------------------------------------------------------------------------- | ---------------------------------------------------- | ----------------------------------------------- |
| Point-to-point              | Each system calls the others directly                                        | Few systems, stable interfaces                       | N x (N-1) connections, spaghetti integration    |
| Hub-and-spoke / ESB         | Central bus mediates, transforms and routes                                  | Heterogeneous legacy estates                         | Central bottleneck, logic creeping into the bus |
| API-led connectivity        | Layers of system, process and experience APIs                                | Enterprises exposing many back-ends to many channels | Too many layers, latency, governance overhead   |
| API gateway + BFF           | Single edge for external clients, one BFF per client type                    | Web and mobile front ends, partner APIs              | Gateway as monolith, BFF duplication            |
| Event backbone / event mesh | Shared streaming platform or connected brokers across domains and regions    | Event-driven enterprises, multi-region, hybrid cloud | Topic sprawl, weak schema governance            |
| Service mesh                | Sidecar or ambient proxies handle mTLS, retries and traffic between services | Large Kubernetes estates                             | Operational complexity, hidden retries          |
| Data mesh / data products   | Domains publish governed data products for analytics                         | Analytics at scale across many domains               | Requires strong platform and governance         |

Most organizations end up with a hybrid: gateway at the edge, direct calls or mesh inside a domain, an event
backbone between domains, and CDC or batch toward the analytics plane.

### 1.6 Default choices by boundary

| Boundary                           | Default                                                  | Alternatives                               |
| ---------------------------------- | -------------------------------------------------------- | ------------------------------------------ |
| Public API for third parties       | REST + OpenAPI, OAuth2, webhooks for events              | GraphQL for data-rich products             |
| Partner / B2B                      | REST or webhooks with signed payloads; files for bulk    | SOAP or EDI/AS2 where mandated             |
| Web and mobile front ends          | REST or GraphQL via BFF; SSE or WebSockets for live data | tRPC in full-stack TypeScript, Connect RPC |
| Inside one bounded context         | Direct calls (REST or gRPC), in-process where possible   | Local events for side effects              |
| Between bounded contexts / domains | Integration events on a broker or log                    | Sync queries with caching and timeouts     |
| Long-running business processes    | Workflow engine or saga orchestrator                     | Choreographed events for simple flows      |
| Operational data to analytics      | CDC or event streams into the lake/warehouse             | Scheduled batch ELT                        |
| Devices and edge                   | MQTT to an edge or cloud broker, bridged to a log        | NATS leaf nodes, HTTP for capable devices  |
| AI assistants and agents           | MCP servers in front of existing APIs                    | A2A for agent-to-agent delegation          |

### 1.7 Non-functional design checklist

- **Security**: authentication per style (OAuth2/OIDC tokens for HTTP, mTLS service identity, SASL/ACLs for
  brokers, HMAC signatures for webhooks, certificates for devices); authorization at the right granularity
  (endpoint, field, topic); payload encryption for sensitive data on shared topics; input validation at every
  trust boundary; least-privilege tools for AI agents.
- **Resilience**: timeouts on every call, retries with exponential backoff and jitter (the "full jitter" variant
  from the AWS Architecture Blog post "Exponential Backoff and Jitter") only for idempotent
  operations, circuit breakers, bulkheads, rate limiting, DLQs with an owner and a replay procedure.
- **Scalability**: stateless request handling, partition keys chosen for even load, consumer parallelism sized to
  partitions, backpressure end to end.
- **Observability**: OpenTelemetry traces propagated through HTTP headers, gRPC metadata and message headers;
  correlation IDs on events; consumer lag, DLQ depth and error budgets as first-class metrics.
- **Governance**: API and event catalogs (Backstage, API portals, AsyncAPI docs), ownership per contract,
  linting and breaking-change checks in CI.
- **Cost**: egress and cross-zone traffic, per-request pricing, broker retention, over-provisioned partitions.
- **Data protection**: classify data per contract; avoid personal data in event keys, logs and long-retention
  topics; plan for deletion requests on immutable logs (crypto-shredding, compaction tombstones).

### 1.8 Failure-mode thinking

Design each integration by asking what happens when things go wrong:

| Failure                    | Synchronous (REST/gRPC)                          | Asynchronous (queue/log)                        |
| -------------------------- | ------------------------------------------------ | ----------------------------------------------- |
| Callee down                | Caller fails or degrades; risk of cascade        | Messages accumulate; consumers catch up later   |
| Callee slow                | Threads and connections pile up; timeouts needed | Lag grows; autoscale consumers, watch retention |
| Duplicate delivery         | Retries without idempotency keys double-apply    | Normal case; consumers must dedupe              |
| Out-of-order delivery      | Rare within one call                             | Expected across partitions; use versions        |
| Poison message / bad input | Returns 4xx to caller                            | Blocks partition or loops; route to DLQ         |
| Schema change              | Clients break at runtime                         | Consumers break later, possibly on replay       |
| Partial failure in a flow  | Caller must compensate                           | Saga compensation via events or orchestrator    |

### 1.9 Anti-patterns to call out

- **Distributed monolith**: long synchronous call chains where every service must be up for anything to work.
- **Chatty integration**: many fine-grained calls per user action; fix with coarser APIs, BFF or GraphQL.
- **Shared database as integration**: hidden coupling through tables; use APIs, events or CDC with outbox.
- **Dual writes**: writing to the DB and publishing to a broker without a transaction; use outbox or CDC.
- **Commands disguised as events**: "events" that expect one specific reaction; make them explicit commands.
- **CRUD event leakage**: publishing raw table changes as the public contract; publish domain-level events.
- **Logic in the pipes**: business rules in the ESB, gateway or broker transformations.
- **Kafka as a task queue for everything**: low-volume work queues with per-message retries fit a queue better.
- **Retry storms**: retries at every layer multiplying load during an incident; retry at one layer with budgets (three
  layers that each try three times can send up to 3 x 3 x 3 = 27 calls to the failing service for one request).
- **One protocol everywhere**: forcing REST, gRPC or Kafka on every interaction regardless of fit.

### 1.10 Reference architectures

These are illustrative compositions, varied by domain on purpose.

- **E-commerce order flow**: browser to BFF over REST or GraphQL; BFF to internal services over gRPC; order
  service commits the order and an outbox row in one transaction; Debezium publishes `OrderPlaced` to Kafka;
  payment, inventory and shipping react; a saga orchestrator handles payment failure compensation; SSE pushes
  status updates to the customer; webhooks notify marketplace partners.
- **IoT telemetry platform**: devices publish over MQTT 5 to a regional broker; a bridge forwards telemetry to
  Kafka; stream processing (Flink) detects anomalies; alerts go out through webhooks and push notifications;
  commands to devices go back over MQTT with QoS 1; dashboards subscribe over WebSockets.
- **B2B SaaS platform**: public REST API with OpenAPI and OAuth2; outbound webhooks following the Standard
  Webhooks spec; nightly bulk exports to object storage as Parquet; internal domains integrated through an event
  backbone with a schema registry.
- **AI assistant platform**: chat UI streams responses over SSE; the agent runtime calls tools through MCP
  servers that wrap existing REST and gRPC APIs with least-privilege scopes; long-running tasks run on a workflow
  engine and report progress via events; A2A delegates specialized tasks to other agents.
- **Legacy modernization**: an anti-corruption layer wraps SOAP and file-based legacy interfaces behind REST and
  events; CDC on the legacy database feeds new services during a strangler-fig migration; traffic shifts
  gradually through the gateway.

### 1.11 Evolution and migration

- **Strangler fig**: route traffic through a gateway or facade, replace capabilities one at a time.
- **Anti-corruption layer**: translate legacy models and protocols so they do not leak into new services.
- **Parallel run and shadow traffic**: compare old and new paths before switching.
- **Contract evolution**: expand and contract (add new field, migrate consumers, remove old field); event
  upcasting for stored events; schema registry compatibility mode set to `BACKWARD` or stricter.
- **Protocol migration**: transcoding at the edge (gRPC to REST via Envoy or Connect, SOAP to REST via Camel)
  lets producers and consumers move independently.

### 1.12 Documenting the decision (ADR template)

Record each significant integration choice as an Architecture Decision Record:

```markdown
# ADR-NNN: <integration between X and Y>

## Context

Consumers, volume, latency budget, consistency need, trust boundary, team capabilities.

## Options considered

1. <Option A> (for example REST + webhooks)
2. <Option B> (for example Kafka integration events)
3. <Option C> (for example gRPC)

## Decision

Chosen option and the drivers that decided it.

## Consequences

Coupling introduced, failure modes, operational cost, security model, migration path, what would make us revisit.
```

---

## How catalog entries are structured

Each entry follows the same shape:

- **What**: one-line definition
- **How it works**: transport, payload format, contract
- **Best for**: the use cases where it earns its place
- **Strengths**: why you would pick it
- **Risks**: what goes wrong in practice
- **Modern tooling**: current ecosystem worth knowing

---

## 2. Synchronous request/response

The caller waits for an answer. Simple mental model, but couples availability and latency of caller and callee.

**Architect's lens**: best for queries and for commands that need an immediate answer. Keep chains short (one or
two hops), set timeouts and budgets, and cache aggressively. Choose REST for reach, gRPC for internal performance,
GraphQL for client-driven aggregation; the choice is mostly about who the consumer is and who owns the contract.

### 2.1 REST (Representational State Transfer)

- **What**: Architectural style for resource-oriented APIs over HTTP, using standard methods (GET, POST, PUT, PATCH,
  DELETE) and status codes.
- **How it works**: Stateless HTTP/1.1, HTTP/2 or HTTP/3; usually JSON payloads; contract described with OpenAPI.
  Leverages HTTP caching (ETag, Cache-Control), content negotiation and idempotent methods.
- **Best for**: Public and partner APIs, CRUD over web and mobile apps, anything that must be easy to consume
  from any language or tool (curl, browsers, API gateways).
- **Strengths**: Universal tooling, cache-friendly, human-readable, easy to secure with OAuth2/OIDC at the gateway,
  mature governance (linting, versioning, API catalogs).
- **Risks**: Over-fetching and under-fetching with fixed endpoints; chatty clients (N+1 calls); inconsistent
  design across teams (naming, errors, pagination) without guidelines; versioning drift; text payloads cost CPU
  and bandwidth at high volume.
- **Modern tooling**: OpenAPI 3.1, RFC 9457 Problem Details for errors, Spectral linting, code generators
  (openapi-generator, Kiota), API gateways (Kong, Apigee, AWS API Gateway), HTTP/3/QUIC.

### 2.2 gRPC (gRPC Remote Procedure Calls)

- **What**: High-performance, contract-first RPC framework originally from Google, now a CNCF project.
- **How it works**: Protocol Buffers (binary) over HTTP/2. Services and messages defined in `.proto` files; client
  and server stubs are generated. Supports unary, server streaming, client streaming and bidirectional streaming,
  plus deadlines and cancellation propagation.
- **Best for**: Internal service-to-service calls, low-latency or high-throughput paths, polyglot microservices,
  streaming between backends, mobile clients on constrained networks.
- **Strengths**: Compact payloads, strong typing, generated clients, built-in streaming, deadlines, well
  supported by service meshes (Istio, Linkerd) and Envoy.
- **Risks**: No native browser support (needs gRPC-Web or a proxy); binary payloads are harder to debug; HTTP/2
  long-lived connections complicate L4 load balancing (need L7 or client-side balancing); schema evolution
  discipline required (never reuse field numbers).
- **Modern tooling**: Buf (linting, breaking-change detection, schema registry), Connect RPC (gRPC-compatible,
  also speaks plain HTTP/JSON, works in browsers), gRPC-Web, grpcurl, Envoy transcoding to REST.

### 2.3 GraphQL

- **What**: Query language and runtime that lets clients request exactly the fields they need from a typed
  schema.
- **How it works**: Single endpoint (usually HTTP POST); strongly typed schema (SDL); queries, mutations and
  subscriptions (subscriptions typically over WebSockets or SSE). Server resolves fields through resolvers.
- **Best for**: Frontend-heavy apps and Backend-for-Frontend (BFF) layers aggregating many backends, mobile apps
  with varied screens, product teams iterating on UI without waiting for new endpoints.
- **Strengths**: No over/under-fetching, single round trip for nested data, self-documenting schema,
  introspection-based tooling, schema evolution through field deprecation instead of versions.
- **Risks**: Expensive or abusive queries (depth, breadth, cost) without limits; N+1 resolver problem (needs
  DataLoader-style batching); HTTP caching is harder (single POST endpoint); authorization must be done per field;
  observability needs per-resolver tracing.
- **Modern tooling**: Apollo Federation and GraphQL Federation for composing subgraphs, Hasura, GraphQL Mesh,
  persisted queries, query cost analysis, Spring for GraphQL, Strawberry (Python).

### 2.4 SOAP (Simple Object Access Protocol)

- **What**: XML-based messaging protocol with formal contracts (WSDL) and a family of WS-* standards.
- **How it works**: XML envelopes, usually over HTTP (also JMS, SMTP). Contract in WSDL/XSD. Optional standards
  for message-level security (WS-Security), reliable messaging (WS-ReliableMessaging) and distributed
  transactions (WS-AtomicTransaction).
- **Best for**: Legacy enterprise and regulated domains (banking, insurance, government, telecom) where existing
  partners mandate it, and where message-level signing/encryption is a contractual requirement.
- **Strengths**: Strict, machine-verifiable contracts; message-level security independent of transport; mature
  tooling in Java and .NET.
- **Risks**: Verbose payloads and parsing cost; complex WS-* stack with interoperability pitfalls; XML attack
  surface (XXE, XML bombs) if parsers are not hardened; shrinking talent pool and tooling investment.
- **Modern tooling**: Apache CXF, Spring Web Services, Jakarta XML Web Services. Common modern approach is to wrap
  SOAP behind a REST facade at the integration layer (API gateway or Apache Camel).

### 2.5 JSON-RPC

- **What**: Minimal, transport-agnostic RPC protocol using JSON.
- **How it works**: Request carries `method`, `params` and `id`; response carries `result` or `error`. Runs over
  HTTP, WebSockets or stdio. No schema by default.
- **Best for**: Simple internal RPC, blockchain nodes (Ethereum), language servers (LSP), and AI tool protocols
  (MCP is built on JSON-RPC 2.0).
- **Strengths**: Tiny spec, easy to implement anywhere, supports batching and notifications.
- **Risks**: No standard schema or discovery; no HTTP caching semantics; error handling and versioning are left to
  you.
- **Modern tooling**: OpenRPC for schema and discovery; libraries in every language.

### 2.6 tRPC

- **What**: End-to-end type-safe RPC for TypeScript, sharing types between client and server without code
  generation.
- **How it works**: Server defines procedures; client infers types directly from the server router. JSON over
  HTTP, with optional WebSocket subscriptions.
- **Best for**: Full-stack TypeScript monorepos (Next.js, React) where client and server ship together.
- **Strengths**: Zero schema duplication, excellent developer experience, refactors propagate through types.
- **Risks**: TypeScript-only, tightly couples client and server; not suited for public or polyglot APIs.
- **Modern tooling**: tRPC v11, Zod validation, TanStack Query integration.

---

## 3. Real-time and push

The server pushes data to the client, avoiding polling.

**Architect's lens**: the hard part is not the protocol but connection state at scale: fan-out, reconnection,
resume from a position, authentication renewal and backpressure. Put a broker or pub/sub backplane behind the
push layer so application services stay stateless, and consider managed push services before building one.

### 3.1 WebSockets

- **What**: Full-duplex, bidirectional channel over a single persistent TCP connection.
- **How it works**: Starts as an HTTP request and upgrades (`Upgrade: websocket`). Then frames flow both ways
  with low overhead. Payload format is up to the application (JSON, binary, STOMP, etc.).
- **Best for**: Chat, collaborative editing, multiplayer games, trading screens, live dashboards with client input.
- **Strengths**: Low latency in both directions, minimal per-message overhead, broad browser support.
- **Risks**: Stateful connections complicate horizontal scaling (sticky sessions or pub/sub backplane like
  Redis); reconnection, heartbeat and backpressure logic needed; some proxies and firewalls drop idle
  connections; no built-in message semantics, auth renewal or delivery guarantees.
- **Modern tooling**: Socket.IO, STOMP over WebSocket (Spring), managed services (AWS API Gateway WebSockets,
  Azure Web PubSub, Ably, Pusher).

### 3.2 Server-Sent Events (SSE)

- **What**: One-way stream of events from server to client over plain HTTP.
- **How it works**: Client opens a long-lived HTTP request (`text/event-stream`); server writes events as text.
  Browser `EventSource` handles automatic reconnection and resume via `Last-Event-ID`.
- **Best for**: Notifications, live feeds, progress updates, and streaming LLM responses token by token.
- **Strengths**: Plain HTTP (works through proxies, gateways and HTTP/2 multiplexing), simpler than WebSockets,
  built-in reconnection.
- **Risks**: Server-to-client only; text only (binary needs encoding); HTTP/1.1 browsers limit connections per
  domain (solved by HTTP/2).
- **Modern tooling**: Native in browsers, Spring WebFlux `Flux<ServerSentEvent>`, FastAPI `StreamingResponse`,
  used by the OpenAI and Anthropic streaming APIs and by MCP Streamable HTTP transport.

### 3.3 Webhooks

- **What**: HTTP callbacks: a provider POSTs an event to a URL the consumer registered.
- **How it works**: Consumer subscribes with an endpoint URL; provider sends signed HTTP requests when events
  occur, retrying on failure.
- **Best for**: SaaS-to-SaaS integration (payments, Git hosting, CRM, messaging), event notification across
  organizational boundaries.
- **Strengths**: Simple, near real-time, no polling, works with any HTTP stack.
- **Risks**: Consumer must be publicly reachable; duplicate and out-of-order delivery (handlers must be
  idempotent); security (verify HMAC signatures, timestamps to block replay, avoid SSRF on registration);
  lost events when the consumer is down longer than the retry window.
- **Modern tooling**: Standard Webhooks spec, CloudEvents payload envelope, Svix and Hookdeck for delivery and
  ingestion, receive-then-enqueue pattern (ack fast, process asynchronously).

**Standard Webhooks details** (from the
[spec](https://github.com/standard-webhooks/standard-webhooks/blob/main/spec/standard-webhooks.md)): headers
`webhook-id`, `webhook-timestamp` and `webhook-signature`; the signed content is `msg_id.timestamp.payload`, sent as
`v1,<base64>` HMAC-SHA256; secrets are Base64 with a `whsec_` prefix. The signature header can carry several
space-separated signatures, which allows key rotation without downtime. Receivers must use a constant-time
comparison (in Java, `MessageDigest.isEqual`). The spec asks for "some allowable tolerance" on the timestamp
without fixing a number; this repo uses five minutes. Retries keep the same `webhook-id` with a new timestamp, so
`webhook-id` is the idempotency key. A 2xx response means success, the recommended request timeout is 15 to 30
seconds, and retries can span several days. The spec makes no ordering promise.

### 3.4 Long polling

- **What**: Client sends a request that the server holds open until data is available or a timeout expires.
- **Best for**: Fallback when WebSockets/SSE are blocked; very simple notification needs.
- **Strengths**: Works everywhere HTTP works.
- **Risks**: Higher latency and server resource use than push protocols; mostly superseded by SSE.

### 3.5 WebTransport

- **What**: Emerging API over HTTP/3 (QUIC) offering bidirectional streams and unreliable datagrams.
- **Best for**: Low-latency media, gaming and real-time apps that suffer from TCP head-of-line blocking.
- **Strengths**: Multiple independent streams, datagrams for loss-tolerant data, faster connection setup.
- **Risks**: Still maturing; uneven browser and server support; HTTP/3 infrastructure required.

---

## 4. Asynchronous messaging and events

Producer and consumer are decoupled in time. The broker absorbs load spikes and outages, at the cost of eventual
consistency and operational complexity.

**Architect's lens**: decide first between a queue (work distribution, commands, delete on consume) and a log
(facts, many consumers, replay). Then decide event granularity, partition keys, retention, schema governance and
DLQ ownership. The broker becomes a tier-0 platform: plan its operations, security and DR as a product.

### 4.1 Message queues (point-to-point and pub/sub brokers)

- **What**: A broker stores messages until consumers process and acknowledge them.
- **How it works**: AMQP 0-9-1 (RabbitMQ), AMQP 1.0 (Azure Service Bus, ActiveMQ Artemis), JMS API (Java), or
  proprietary APIs (AWS SQS/SNS, Google Pub/Sub). Supports queues, topics, routing, acknowledgements, retries,
  dead-letter queues (DLQ), delayed delivery and priority.
- **Best for**: Task distribution and work queues, command processing, decoupling services, absorbing traffic
  spikes, background jobs.
- **Strengths**: Temporal decoupling, per-message acknowledgement and retries, flexible routing, load leveling.
- **Risks**: Messages are consumed and gone (no replay by default); ordering guarantees are limited; poison
  messages need DLQ handling; at-least-once delivery means consumers must be idempotent; broker becomes critical
  infrastructure.
- **Modern tooling**: RabbitMQ (quorum queues, streams), Amazon SQS/SNS, Azure Service Bus, Google Pub/Sub,
  Spring AMQP, Spring Cloud Stream.

### 4.2 Event streaming (distributed log)

- **What**: Append-only, partitioned, replicated log where events are retained and can be replayed.
- **How it works**: Producers append to topic partitions; consumers track their own offsets in consumer groups.
  Ordering is guaranteed per partition (by key). Retention by time, size or log compaction.
- **Best for**: Event-driven architectures, event sourcing, real-time analytics, data pipelines, feeding many
  independent consumers from one source of truth, CDC fan-out.
- **Strengths**: Very high throughput, replay and reprocessing, many consumers without extra cost, durable
  history, exactly-once semantics within Kafka transactions.
- **Risks**: Operational complexity (partitioning, rebalancing, retention, sizing); partition count limits
  consumer parallelism; schema governance is mandatory; not a fit for per-message routing or low-volume task
  queues; consumer lag monitoring needed.
- **Modern tooling**: Apache Kafka (KRaft mode, no ZooKeeper; Queues for Kafka share groups), Redpanda,
  Apache Pulsar, Amazon Kinesis, Confluent/Apicurio Schema Registry, Kafka Streams, Apache Flink.

### 4.3 MQTT (Message Queuing Telemetry Transport)

- **What**: Lightweight publish/subscribe protocol designed for constrained devices and unreliable networks.
- **How it works**: Clients connect to a broker over TCP (or WebSockets), publish to hierarchical topics
  (`plant/line1/temp`) and subscribe with wildcards. Three QoS levels (0 at most once, 1 at least once,
  2 exactly once), retained messages, Last Will and Testament, persistent sessions.
- **Best for**: IoT, telemetry, sensors, connected vehicles, mobile push on poor networks.
- **Strengths**: Tiny header (2 bytes minimum), low power and bandwidth use, handles intermittent connectivity.
- **Risks**: No query or request/response semantics beyond MQTT 5 conventions; topic design and ACLs need care;
  payload format is undefined (needs a convention like Sparkplug B); not built for large payloads or long-term
  storage (bridge to Kafka or a time-series DB); device security (TLS, certificates) is hard on constrained
  hardware.
- **Modern tooling**: MQTT 5, EMQX, HiveMQ, Mosquitto, AWS IoT Core, Sparkplug B for industrial IoT.

### 4.4 NATS

- **What**: Lightweight, high-performance messaging system supporting pub/sub, request/reply and queue groups.
- **How it works**: Simple text-based protocol over TCP; subject-based addressing with wildcards. JetStream adds
  persistence, replay, key-value and object stores.
- **Best for**: Cloud-native and edge messaging, service-to-service request/reply without HTTP, low-latency
  control planes.
- **Strengths**: Single small binary, very low latency, simple operations, multi-tenancy and leaf nodes for edge.
- **Risks**: Smaller ecosystem than Kafka/RabbitMQ; core NATS is at-most-once (need JetStream for durability).
- **Modern tooling**: NATS JetStream, Synadia Cloud.

---

## 5. Data integration

Integration at the data layer rather than the API layer.

**Architect's lens**: data-layer integration is efficient for bulk and analytics but couples consumers to storage
schemas. Publish domain-level contracts (outbox, data products) rather than raw tables, and keep operational
integration on APIs and events.

### 5.1 Change Data Capture (CDC)

- **What**: Streams row-level changes from a database's transaction log as events.
- **How it works**: Connector reads the WAL/binlog/redo log and publishes insert/update/delete events, usually
  into Kafka.
- **Best for**: Syncing data to search indexes, caches, data lakes and other services; strangler-fig migrations
  off legacy systems; implementing the transactional outbox.
- **Strengths**: No dual-write problem, no changes to application code, low latency, captures every change.
- **Risks**: Exposes internal table schema as a contract (use the outbox pattern to publish domain events
  instead); schema changes ripple downstream; initial snapshot and log retention need planning.
- **Modern tooling**: Debezium, Kafka Connect, AWS DMS, Fivetran, Airbyte.
- **Outbox with CDC**: the Debezium
  [Outbox Event Router](https://debezium.io/documentation/reference/stable/transformations/outbox-event-router.html)
  reads an outbox table whose default columns are `id`, `aggregatetype`, `aggregateid`, `type` and `payload`. With
  a polling relay instead, run more than one relay only with row locking such as `SELECT ... FOR UPDATE SKIP LOCKED`
  where the database supports it, and prune published outbox rows and consumer dedupe rows once they are older than
  the broker's redelivery window.

### 5.2 Batch and file transfer (ETL/ELT)

- **What**: Periodic bulk exchange of files or extracts.
- **How it works**: CSV, fixed-width, XML, Parquet or Avro files over SFTP, object storage (S3, GCS, Azure Blob)
  or managed file transfer (MFT); scheduled ETL/ELT jobs.
- **Best for**: Large volumes where latency is not critical, regulatory reporting, bank and payment
  clearing files, data warehouse loads, partners without API capability.
- **Strengths**: Efficient for bulk, simple to audit and reprocess, decoupled in time.
- **Risks**: High latency (hours or days), partial-file and duplicate-run handling, schema drift, error
  discovery happens late.
- **Modern tooling**: Apache Airflow, dbt, Apache Spark, Spring Batch, object-storage event notifications to
  trigger processing.

### 5.3 Shared database (anti-pattern, mostly)

- **What**: Multiple applications read and write the same database.
- **Best for**: Rarely justified; sometimes acceptable for read-only reporting replicas.
- **Risks**: Tight coupling through schema, no ownership boundaries, impossible to evolve independently,
  contention and hidden dependencies. Prefer APIs, events or CDC.

---

## 6. AI and agent integration

New protocols for connecting LLM-based agents to tools, data and each other.

**Architect's lens**: treat agents as a new, untrusted consumer class. Expose coarse, task-oriented tools over
existing APIs rather than raw endpoints; enforce least privilege, per-user authorization, audit logs and rate
limits; assume tool outputs can carry prompt injection.

### 6.1 MCP (Model Context Protocol)

- **What**: Open protocol (introduced by Anthropic, donated in December 2025 to the Agentic AI Foundation, a Linux
  Foundation directed fund) for connecting AI applications to tools, resources and prompts exposed by servers.
- **How it works**: JSON-RPC 2.0 over stdio (local) or Streamable HTTP with SSE (remote). Servers expose tools,
  resources and prompts with JSON Schema; clients discover them at runtime. OAuth 2.1 for remote authorization
  (optional; HTTP transports should follow it, and servers must reject tokens not issued for them). Streamable
  HTTP (since revision 2025-03-26) sends each request as a POST and answers with one JSON object or an SSE stream
  scoped to that request. Revision 2026-07-28 removed protocol-level sessions and the `initialize` handshake, moved
  long-running tasks into an official extension and documents OpenTelemetry trace context in `_meta`
  ([changelog](https://modelcontextprotocol.io/specification/2026-07-28/changelog)). The tools spec asks servers
  to validate inputs, enforce access control, rate-limit and sanitize outputs, and clients to log tool use for
  audit ([tools](https://modelcontextprotocol.io/specification/latest/server/tools)).
- **Best for**: Giving AI assistants and agents access to internal systems, APIs and data in a standard way,
  instead of writing a custom integration per model or agent framework.
- **Strengths**: Write once, use from any MCP-capable client; runtime discovery; growing ecosystem.
- **Risks**: Prompt injection through tool outputs; over-privileged tools; tool sprawl and token cost of large
  tool lists; specification still evolving.

### 6.2 A2A (Agent2Agent Protocol)

- **What**: Open protocol (started by Google, a Linux Foundation project since June 2025) for agents to discover
  and delegate tasks to other agents. Version 1.0 is the first stable specification (Linux Foundation, April 2026).
- **How it works**: JSON-RPC, gRPC or HTTP+JSON bindings, with SSE streaming and webhook push notifications;
  agents publish an Agent Card at `/.well-known/agent-card.json`; tasks have lifecycle states (submitted, working,
  input required, auth required, completed, failed, canceled, rejected) and can be long-running. Agents
  collaborate without access to each other's internal state, memory or tools
  ([spec](https://a2a-protocol.org/latest/specification/)).
- **Best for**: Multi-agent systems across vendors or teams. Complements MCP: MCP connects an agent to tools, A2A
  connects agents to agents.
- **Risks**: Young ecosystem; trust, authorization and auditing across agents remain hard design problems.

---

## 7. Cross-cutting building blocks

Patterns that apply across the protocols above.

| Concern                | Pattern / standard                                                                              |
| ---------------------- | ----------------------------------------------------------------------------------------------- |
| Contracts              | OpenAPI (REST), Protobuf + Buf (gRPC), GraphQL SDL, AsyncAPI (events), JSON Schema, Avro        |
| Event envelope         | CloudEvents (CNCF) for consistent event metadata across brokers and webhooks                    |
| Reliable publishing    | Transactional Outbox (often with CDC), avoids dual writes                                       |
| Reliable consuming     | Idempotent consumer / Inbox, deduplication keys, DLQ, retries with exponential backoff          |
| Distributed workflows  | Saga (choreography or orchestration), durable execution (Temporal, Camunda, AWS Step Functions) |
| Resilience             | Timeouts, retries with jitter, circuit breaker, bulkhead, rate limiting (Resilience4j)          |
| Edge and composition   | API Gateway, Backend-for-Frontend (BFF), GraphQL Federation                                     |
| Service-to-service     | Service mesh (Istio, Linkerd) for mTLS, retries and traffic policy                              |
| Observability          | OpenTelemetry traces with context propagation across HTTP, gRPC and message headers             |
| Integration frameworks | Apache Camel, Spring Integration (Enterprise Integration Patterns implementations)              |

---

## 8. Comparison table

| Pattern       | Style             | Direction            | Payload            | Contract        | Latency    | Browser   | Coupling      | Typical use                  |
| ------------- | ----------------- | -------------------- | ------------------ | --------------- | ---------- | --------- | ------------- | ---------------------------- |
| REST          | Sync req/resp     | Client to server     | JSON (text)        | OpenAPI         | Medium     | Yes       | Medium        | Public APIs, CRUD            |
| gRPC          | Sync + streaming  | Bidirectional        | Protobuf (binary)  | .proto          | Low        | Via proxy | High          | Internal microservices       |
| GraphQL       | Sync req/resp     | Client to server     | JSON               | SDL             | Medium     | Yes       | Medium        | BFF, complex UIs             |
| SOAP          | Sync req/resp     | Client to server     | XML                | WSDL            | High       | Limited   | High          | Legacy enterprise, B2B       |
| JSON-RPC      | Sync req/resp     | Either               | JSON               | Optional        | Low        | Yes       | Medium        | Tools, LSP, MCP              |
| tRPC          | Sync req/resp     | Client to server     | JSON               | TS types        | Medium     | Yes       | Very high     | Full-stack TypeScript        |
| WebSockets    | Persistent        | Bidirectional        | Any                | None            | Very low   | Yes       | Medium        | Chat, collaboration, games   |
| SSE           | Persistent        | Server to client     | Text               | None            | Low        | Yes       | Low           | Notifications, LLM streaming |
| Webhooks      | Async callback    | Server to client     | JSON               | Provider docs   | Low        | No        | Low           | SaaS events                  |
| Message queue | Async             | Producer to consumer | Any                | AsyncAPI        | Low-medium | No        | Low           | Work queues, commands        |
| Event stream  | Async             | Producer to many     | Avro/Protobuf/JSON | Schema registry | Low-medium | No        | Very low      | Event-driven, analytics, CDC |
| MQTT          | Async pub/sub     | Device to broker     | Any (small)        | Convention      | Low        | Via WS    | Low           | IoT, telemetry               |
| NATS          | Async + req/reply | Any                  | Any                | Convention      | Very low   | Via WS    | Low           | Cloud-native, edge           |
| CDC           | Async             | DB to consumers      | Change events      | Table schema    | Low        | No        | High (schema) | Data sync, outbox            |
| Batch/file    | Scheduled         | One-way              | Files              | File spec       | Very high  | No        | Low           | Bulk, reporting, B2B         |
| MCP           | Sync + streaming  | Agent to tools       | JSON-RPC           | JSON Schema     | Medium     | N/A       | Low           | AI tool access               |

---

## 9. Decision guide

Shortcut for common cases. For non-trivial decisions, run the framework in section 1 and record an ADR.

1. **Public or partner API?** Start with REST + OpenAPI. Add webhooks for event notification to partners.
2. **Internal, latency-sensitive, polyglot services?** gRPC (or Connect RPC if browsers must call it too).
3. **Many UI screens aggregating many backends?** GraphQL as a BFF or federated graph.
4. **Server needs to push to browsers?** SSE for one-way, WebSockets for two-way.
5. **Caller should not wait, or work must survive outages?** Message queue for commands and tasks.
6. **Many consumers, replay, or event-driven architecture?** Event streaming (Kafka or equivalent).
7. **Devices on constrained or unreliable networks?** MQTT, bridged to Kafka for backend processing.
8. **Need to propagate database changes without dual writes?** CDC with the transactional outbox.
9. **Large volume, latency tolerant?** Batch/file transfer.
10. **Exposing systems to AI agents?** MCP server in front of existing APIs, with least-privilege tools.
11. **Existing partner mandates SOAP?** Keep it at the edge; wrap with a REST facade internally.

Rule of thumb: most real systems combine several. A typical setup uses REST at the edge, gRPC between services,
Kafka for domain events, an outbox for reliable publishing, SSE or WebSockets for the UI, and webhooks for
external partners.

---

## 10. Examples in this repository

Runnable and copy-paste examples that articles and slides quote verbatim.

| Path                                               | What it shows                                                                          |
| -------------------------------------------------- | -------------------------------------------------------------------------------------- |
| `examples/contracts/orders.openapi.yaml`           | REST edge API: `202 Accepted`, required `Idempotency-Key`, RFC 9457 problem responses  |
| `examples/contracts/inventory.proto`               | Internal gRPC query; `reserved` field numbers for safe schema evolution                |
| `examples/contracts/order-events.asyncapi.yaml`    | AsyncAPI 3.0 contract for the `OrderPlaced` integration event, keyed by order ID       |
| `examples/contracts/order-placed.cloudevent.json`  | The same event in a CloudEvents 1.0 envelope                                           |
| `examples/contracts/order-status.mcp-tool.json`    | A read-only, narrowly scoped MCP tool definition over the existing orders API          |
| `docs/adr/ADR-001-order-placed-events.md`          | A filled-in ADR using the template in section 1.12                                     |
| `examples/java-reliability/.../OrderService.java`  | Order row and outbox row written in one local transaction (no dual write)              |
| `examples/java-reliability/.../OutboxRelay.java`   | Polling relay; a crash between publish and mark re-sends, so delivery is at-least-once |
| `examples/java-reliability/.../IdempotentConsumer` | Dedupe table insert and side effect in one transaction; duplicates are skipped         |
| `examples/java-reliability/.../Retry.java`         | Capped exponential backoff with full jitter, for idempotent calls only                 |
| `examples/java-reliability/.../WebhookSignature`   | Standard Webhooks HMAC-SHA256 verification with a 5-minute timestamp tolerance         |

The Java module uses Java 25, plain JDBC on in-memory H2 and JUnit 5, so `make test` runs without Docker or a
broker. In production, replace the polling relay with CDC (Debezium outbox event router) when the database and
platform support it, and put the publisher on a real broker client.

Shared diagrams live in `docs/diagrams/`: `decision-flow`, `sync-vs-async`, `reference-architecture`,
`outbox-sequence`, `webhook-receiver`, `contract-gates`.

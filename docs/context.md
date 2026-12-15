# Integration Patterns Compared: Context

Source of truth for articles, talks and examples built from this repository. Reference context for comparing
system integration protocols and patterns: what each one is, how it works, where it fits, and where it hurts.
Grouped by interaction style, then summarized in a comparison table and a decision guide.

## 0. Article brief

Use this section when writing articles, slides or posts from this file.

### Goal

Help engineers and architects pick the right integration style for each interaction, instead of defaulting to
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
6. Modern options worth highlighting: Connect RPC, GraphQL Federation, SSE for LLM streaming, Kafka KRaft and
   share groups, NATS JetStream, CDC with Debezium, MCP and A2A.

### Possible angles (one per platform/article)

- Decision guide: "Which integration style for which job" (sections 7 and 8).
- Deep dive: sync vs async trade-offs with failure scenarios (sections 1 and 3).
- Real-time on the web: WebSockets vs SSE vs WebTransport vs long polling (section 2).
- Reliability patterns across protocols: outbox, idempotency, DLQ, sagas (section 6).
- Integration in the AI era: MCP and A2A next to REST, gRPC and events (section 5).
- Legacy modernization: wrapping SOAP and batch files, strangler fig with CDC (sections 1.4, 4).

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

## How entries are structured

Each entry follows the same shape:

- **What**: one-line definition
- **How it works**: transport, payload format, contract
- **Best for**: the use cases where it earns its place
- **Strengths**: why you would pick it
- **Risks**: what goes wrong in practice
- **Modern tooling**: current ecosystem worth knowing

---

## 1. Synchronous request/response

The caller waits for an answer. Simple mental model, but couples availability and latency of caller and callee.

### 1.1 REST (Representational State Transfer)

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

### 1.2 gRPC (gRPC Remote Procedure Calls)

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

### 1.3 GraphQL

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

### 1.4 SOAP (Simple Object Access Protocol)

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

### 1.5 JSON-RPC

- **What**: Minimal, transport-agnostic RPC protocol using JSON.
- **How it works**: Request carries `method`, `params` and `id`; response carries `result` or `error`. Runs over
  HTTP, WebSockets or stdio. No schema by default.
- **Best for**: Simple internal RPC, blockchain nodes (Ethereum), language servers (LSP), and AI tool protocols
  (MCP is built on JSON-RPC 2.0).
- **Strengths**: Tiny spec, easy to implement anywhere, supports batching and notifications.
- **Risks**: No standard schema or discovery; no HTTP caching semantics; error handling and versioning are left to
  you.
- **Modern tooling**: OpenRPC for schema and discovery; libraries in every language.

### 1.6 tRPC

- **What**: End-to-end type-safe RPC for TypeScript, sharing types between client and server without code
  generation.
- **How it works**: Server defines procedures; client infers types directly from the server router. JSON over
  HTTP, with optional WebSocket subscriptions.
- **Best for**: Full-stack TypeScript monorepos (Next.js, React) where client and server ship together.
- **Strengths**: Zero schema duplication, excellent developer experience, refactors propagate through types.
- **Risks**: TypeScript-only, tightly couples client and server; not suited for public or polyglot APIs.
- **Modern tooling**: tRPC v11, Zod validation, TanStack Query integration.

---

## 2. Real-time and push

The server pushes data to the client, avoiding polling.

### 2.1 WebSockets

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

### 2.2 Server-Sent Events (SSE)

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

### 2.3 Webhooks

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

### 2.4 Long polling

- **What**: Client sends a request that the server holds open until data is available or a timeout expires.
- **Best for**: Fallback when WebSockets/SSE are blocked; very simple notification needs.
- **Strengths**: Works everywhere HTTP works.
- **Risks**: Higher latency and server resource use than push protocols; mostly superseded by SSE.

### 2.5 WebTransport

- **What**: Emerging API over HTTP/3 (QUIC) offering bidirectional streams and unreliable datagrams.
- **Best for**: Low-latency media, gaming and real-time apps that suffer from TCP head-of-line blocking.
- **Strengths**: Multiple independent streams, datagrams for loss-tolerant data, faster connection setup.
- **Risks**: Still maturing; uneven browser and server support; HTTP/3 infrastructure required.

---

## 3. Asynchronous messaging and events

Producer and consumer are decoupled in time. The broker absorbs load spikes and outages, at the cost of eventual
consistency and operational complexity.

### 3.1 Message queues (point-to-point and pub/sub brokers)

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

### 3.2 Event streaming (distributed log)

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

### 3.3 MQTT (Message Queuing Telemetry Transport)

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

### 3.4 NATS

- **What**: Lightweight, high-performance messaging system supporting pub/sub, request/reply and queue groups.
- **How it works**: Simple text-based protocol over TCP; subject-based addressing with wildcards. JetStream adds
  persistence, replay, key-value and object stores.
- **Best for**: Cloud-native and edge messaging, service-to-service request/reply without HTTP, low-latency
  control planes.
- **Strengths**: Single small binary, very low latency, simple operations, multi-tenancy and leaf nodes for edge.
- **Risks**: Smaller ecosystem than Kafka/RabbitMQ; core NATS is at-most-once (need JetStream for durability).
- **Modern tooling**: NATS JetStream, Synadia Cloud.

---

## 4. Data integration

Integration at the data layer rather than the API layer.

### 4.1 Change Data Capture (CDC)

- **What**: Streams row-level changes from a database's transaction log as events.
- **How it works**: Connector reads the WAL/binlog/redo log and publishes insert/update/delete events, usually
  into Kafka.
- **Best for**: Syncing data to search indexes, caches, data lakes and other services; strangler-fig migrations
  off legacy systems; implementing the transactional outbox.
- **Strengths**: No dual-write problem, no changes to application code, low latency, captures every change.
- **Risks**: Exposes internal table schema as a contract (use the outbox pattern to publish domain events
  instead); schema changes ripple downstream; initial snapshot and log retention need planning.
- **Modern tooling**: Debezium, Kafka Connect, AWS DMS, Fivetran, Airbyte.

### 4.2 Batch and file transfer (ETL/ELT)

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

### 4.3 Shared database (anti-pattern, mostly)

- **What**: Multiple applications read and write the same database.
- **Best for**: Rarely justified; sometimes acceptable for read-only reporting replicas.
- **Risks**: Tight coupling through schema, no ownership boundaries, impossible to evolve independently,
  contention and hidden dependencies. Prefer APIs, events or CDC.

---

## 5. AI and agent integration

New protocols for connecting LLM-based agents to tools, data and each other.

### 5.1 MCP (Model Context Protocol)

- **What**: Open protocol (introduced by Anthropic, now broadly adopted) for connecting AI applications to tools,
  resources and prompts exposed by servers.
- **How it works**: JSON-RPC 2.0 over stdio (local) or Streamable HTTP with SSE (remote). Servers expose tools,
  resources and prompts with JSON Schema; clients discover them at runtime. OAuth 2.1 for remote authorization.
- **Best for**: Giving AI assistants and agents access to internal systems, APIs and data in a standard way,
  instead of writing a custom integration per model or agent framework.
- **Strengths**: Write once, use from any MCP-capable client; runtime discovery; growing ecosystem.
- **Risks**: Prompt injection through tool outputs; over-privileged tools; tool sprawl and token cost of large
  tool lists; specification still evolving.

### 5.2 A2A (Agent2Agent Protocol)

- **What**: Open protocol (Linux Foundation project, started by Google) for agents to discover and delegate tasks
  to other agents.
- **How it works**: JSON-RPC over HTTP with SSE streaming; agents publish an Agent Card describing capabilities;
  tasks have lifecycle states and can be long-running.
- **Best for**: Multi-agent systems across vendors or teams.
- **Risks**: Early ecosystem; trust, authorization and auditing across agents are open problems.

---

## 6. Cross-cutting building blocks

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

## 7. Comparison table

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

## 8. Decision guide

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

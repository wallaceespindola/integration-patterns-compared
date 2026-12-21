---
marp: true
theme: default
paginate: true
size: 16:9
footer: 'Integration Patterns Compared'
style: |
  @import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=JetBrains+Mono:wght@400;500&display=swap');
  :root {
    --ink: #0b1530; --text: #1e293b; --muted: #64748b; --line: #e2e8f0;
    --teal: #14b8a6; --teal-dark: #0f766e; --teal-soft: #ecfdf9; --indigo: #6366f1;
  }
  section {
    font-family: 'Inter', 'Helvetica Neue', Arial, sans-serif;
    font-size: 26px; line-height: 1.5; color: var(--text);
    padding: 64px 80px 70px;
    background:
      radial-gradient(circle at 100% 0%, rgba(20, 184, 166, 0.10), transparent 32%),
      radial-gradient(circle at 0% 100%, rgba(99, 102, 241, 0.08), transparent 30%),
      #f8fafc;
    justify-content: flex-start;
  }
  h1 {
    position: relative; font-size: 44px; font-weight: 800; letter-spacing: -0.02em;
    color: var(--ink); margin: 0 0 26px; padding-top: 22px;
  }
  h1::before {
    content: ''; position: absolute; top: 0; left: 0; width: 72px; height: 6px; border-radius: 3px;
    background: linear-gradient(90deg, var(--teal), var(--indigo));
  }
  h2 { color: var(--ink); }
  strong { color: var(--teal-dark); font-weight: 700; }
  a { color: var(--teal-dark); text-decoration: none; }
  ul { list-style: none; padding-left: 0; margin: 0 0 18px; }
  ul > li { position: relative; padding-left: 34px; margin: 10px 0; }
  ul > li::before {
    content: ''; position: absolute; left: 4px; top: 0.55em; width: 12px; height: 12px; border-radius: 3px;
    background: linear-gradient(135deg, var(--teal), var(--indigo));
  }
  ol { list-style: none; counter-reset: step; padding-left: 0; margin: 0; }
  ol > li { counter-increment: step; position: relative; padding-left: 52px; margin: 9px 0; font-size: 24px; }
  ol > li::before {
    content: counter(step); position: absolute; left: 0; top: 2px; width: 34px; height: 34px; border-radius: 50%;
    background: var(--ink); color: #fff; font-size: 17px; font-weight: 700; text-align: center; line-height: 34px;
  }
  ul + p, ol + p, table + p {
    margin-top: 18px; padding: 16px 24px; border-left: 6px solid var(--teal); border-radius: 0 14px 14px 0;
    background: var(--teal-soft); color: var(--ink); font-weight: 500;
  }
  code {
    font-family: 'JetBrains Mono', Menlo, Consolas, monospace; font-size: 0.86em; font-variant-ligatures: none;
    background: #e6f7f4; color: var(--teal-dark); padding: 2px 8px; border-radius: 6px;
  }
  pre {
    background: #0f172a; border-radius: 16px; padding: 18px 26px; margin: 0;
    box-shadow: 0 18px 40px -18px rgba(15, 23, 42, 0.55); font-size: 0.52em; line-height: 1.45;
  }
  pre code { background: none; color: #e2e8f0; padding: 0; font-size: 1em; }
  pre + p { margin-top: 10px; font-size: 18px; color: var(--muted); }
  pre + p code { background: none; color: var(--muted); padding: 0; }
  .hljs-keyword, .hljs-built_in { color: #c4b5fd; }
  .hljs-title, .hljs-title.function_ { color: #5eead4; }
  .hljs-string { color: #fcd34d; }
  .hljs-comment { color: #94a3b8; font-style: italic; }
  .hljs-type, .hljs-class { color: #7dd3fc; }
  .hljs-literal, .hljs-number { color: #fda4af; }
  .hljs-variable, .hljs-params { color: #bae6fd; }
  table {
    display: table; border-collapse: separate; border-spacing: 0; width: 100%; font-size: 19px;
    border-radius: 14px; overflow: hidden; box-shadow: 0 10px 30px -18px rgba(15, 23, 42, 0.45);
  }
  th { background: var(--ink); color: #fff; font-weight: 600; text-align: left; padding: 7px 20px; border: none; }
  td { background: #fff; padding: 5px 20px; border: none; border-bottom: 1px solid var(--line); }
  tr:nth-child(even) td { background: #f1f5f9; }
  td:first-child { font-weight: 600; color: var(--ink); }
  footer { left: 80px; bottom: 26px; font-size: 15px; color: var(--muted); letter-spacing: 0.04em; }
  section::after {
    right: 64px; bottom: 22px; font-size: 15px; font-weight: 600; color: #fff;
    background: var(--ink); border-radius: 999px; padding: 4px 14px;
  }
  section.diagram p { text-align: center; }
  section.diagram img {
    background: #fff; border-radius: 18px; padding: 18px;
    box-shadow: 0 18px 40px -20px rgba(15, 23, 42, 0.45);
  }
  section.diagram p:last-child:not(:has(img)) {
    margin-top: 22px; font-size: 24px; color: var(--ink);
  }
  section.lead {
    justify-content: center; padding: 80px 110px;
    color: #e2e8f0;
    background:
      radial-gradient(circle at 85% 15%, rgba(45, 212, 191, 0.35), transparent 40%),
      radial-gradient(circle at 5% 95%, rgba(99, 102, 241, 0.45), transparent 45%),
      linear-gradient(135deg, #0b1530 0%, #111c44 60%, #1e1b4b 100%);
  }
  section.lead h1 {
    font-size: 76px; line-height: 1.08; margin-bottom: 18px; padding-top: 30px;
    color: #ffffff;
  }
  section.lead h1::before { width: 96px; height: 8px; border-radius: 4px; }
  section.lead h2 { color: #cbd5e1; font-size: 34px; font-weight: 500; margin: 0 0 46px; }
  section.lead p { color: #cbd5e1; font-size: 23px; margin: 4px 0; }
  section.lead strong { color: #fff; }
  section.lead a { color: #5eead4; }
  section.bigcode pre { font-size: 0.62em; }
  section.midcode pre { font-size: 0.56em; }
  section.smallcode pre { font-size: 0.5em; }
  pre + pre { margin-top: 16px; }
  .hljs-attr, .hljs-attribute { color: #7dd3fc; }
---

<!-- _class: lead -->
<!-- _footer: '' -->
<!-- _paginate: false -->

# Integration Patterns Compared: Choose by Interaction, Not by Protocol

## A solution architect's decision framework

**Wallace Espindola**
Solution Architect

<wallace.espindola@gmail.com>
linkedin.com/in/wallaceespindola | github.com/wallaceespindola

<!--
Hi, I'm Wallace. This talk is about how I choose integration styles: REST, gRPC, queues, event streams, webhooks, MCP and the rest.
My main point fits in one sentence: there is no best protocol, only the best fit for a given interaction. I'll walk through the questions I ask, the trade-offs behind them, and the reliability patterns that make any choice hold up in production.
Everything I show, including the contracts, an ADR and a small Java module with tests, is in a public repo. Link at the end.
-->

---

# The situation

- A team picks **one protocol** and uses it for every interaction
- REST everywhere, or gRPC everywhere, or Kafka everywhere
- Each choice works for some interactions and hurts others
- Real systems mix styles: REST at the edge, gRPC inside, events between domains

The decision is made **per interaction**, not once per system.

<!--
A common pattern: one protocol is chosen up front and every new integration gets forced into it. That's actually one of the anti-patterns I'll come back to.
Choosing an integration style is a trade-off between coupling, consistency, latency, operability and cost. And that trade-off is different for a checkout request, a telemetry stream from a device and a partner notification.
So instead of a protocol ranking, I'll give you a way to classify each interaction first.
-->

---

# Classify the interaction first

1. **Synchronous request/response**: REST, gRPC, GraphQL, SOAP, JSON-RPC, tRPC
2. **Real-time push**: WebSockets, SSE, webhooks, long polling, WebTransport
3. **Asynchronous messaging**: queues, event streams, MQTT, NATS
4. **Data integration**: CDC, batch and file transfer
5. **AI and agent integration**: MCP, A2A

The category narrows the choice more than any feature list.

<!--
These are the five interaction categories I use. Once you know which one you are in, the list of candidates gets short.
A feature comparison across all of these at once doesn't help much. Comparing SSE against Kafka, for example, makes little sense: they solve different problems.
-->

---

# Questions before naming a protocol

- Who is the consumer: browser, mobile, partner, service, device, AI agent?
- Does the caller need the answer to continue?
- Is it a **query**, a **command** or an **event**?
- How many consumers, now and in two years?
- Which consistency does the business accept? Must order be preserved, per what key?
- Which trust boundary is crossed? **What can the team operate at 3am?**

<!--
I ask these for every integration before anybody names a technology.
Whether the caller needs the answer decides sync or async. The number of consumers decides point-to-point or pub/sub. Ordering drives the partitioning strategy.
And the last one is the one people skip. A broker your team cannot run is worse than a simpler synchronous design.
-->

---

# Quality attributes and what they favor

| Driver | Favors | Be careful with |
| --- | --- | --- |
| Low latency | gRPC, WebSockets, NATS | Long sync chains, chatty REST |
| High availability | Async messaging, event streaming, caching | Deep sync call graphs |
| Loose coupling | Events, published contracts | Shared database, shared models |
| Strong consistency | Sync calls in one bounded context | Sagas where lag is not acceptable |
| Auditability, replay | Event streaming, immutable files | Queues that delete on consume |
| Interoperability | REST + OpenAPI, webhooks, CloudEvents | tRPC, proprietary SDKs |

<!--
This is a subset of the table in the repo's context file. Read it per driver. If low latency is what matters, gRPC, WebSockets and NATS come up, and long synchronous chains are the risk.
If you need replay, a queue that deletes messages on consume is the wrong tool, and an event stream is the natural fit.
The point is that each quality attribute pulls you toward different styles, so you rank the attributes for the interaction first.
-->

---

# Loose coupling has six dimensions

| Coupling | Tight | Loose |
| --- | --- | --- |
| Temporal | REST, gRPC, SOAP | Queues, event streams, batch files |
| Location | Point-to-point URLs | Broker topics, service discovery |
| Format | Shared DB tables, CDC on raw tables | Published contracts with compatibility rules |
| Semantic | Commands, RPC | Events ("this happened") |
| Platform | tRPC, Java RMI, JMS clients | HTTP, AMQP 1.0, MQTT, Protobuf |
| Deployment | Shared libraries, tRPC monorepo | Versioned contracts, tolerant readers |

<!--
"Loosely coupled" is not one property. I evaluate each dimension separately.
An event on a broker removes temporal and location coupling, but if the payload is a raw table row from CDC, the format coupling is still tight. tRPC is great for developer speed inside one TypeScript codebase, and it couples platform and deployment.
So when someone says a design is loosely coupled, I ask: in which of these six?
-->

---

<!-- _class: diagram -->

# Sync vs async: availability multiplies

![w:940](diagrams/sync-vs-async.png)

<!--
Synchronous calls couple availability and latency. If a request depends on five services at 99.9% each, the chain's ceiling is about 99.5%: 0.999 to the power of five.
An asynchronous boundary breaks the multiplication. The client sees only service A; B, C and D catch up later from the broker.
The cost is eventual consistency, idempotency and ordering concerns. A common hybrid: accept synchronously with 202 Accepted, process asynchronously, and notify through a webhook, SSE or a status resource.
-->

---

# Queries, commands and events

- **Query**: asks for data, changes nothing. Fits request/response
- **Command**: asks one receiver to do something, can be rejected. Fits queues
- **Event**: states a fact that already happened. Fits pub/sub or logs
- Thin events bring callbacks back; fat events spread data and schema further

A "PleaseSendEmail" event is a command in disguise.

<!--
Mixing these three up is a frequent design smell. The publisher of an event does not know or care who reacts. If your event expects one specific reaction, it is really a command, and it should be one.
On event styles: event notification is thin, "order 42 changed", and consumers call back for details. Event-carried state transfer is fat and lets consumers keep local copies. Event sourcing makes the log the system of record.
Keep internal domain events separate from the integration events you publish.
-->

---

<!-- _class: diagram -->

# The decision flow

![h:450](diagrams/decision-flow.png)

<!--
This is the shortcut version, and it is in the repo as a diagram.
First question: does the caller need the answer to continue? If yes, the consumer type decides: REST and OpenAPI for partners and the public, gRPC or Connect RPC between internal services, GraphQL through a BFF for many UI screens, and an MCP server in front of existing APIs for AI agents.
If no: push to a browser is SSE for one-way and WebSockets for two-way, push to another company is signed webhooks. Otherwise it is a queue for a command with one consumer, an event stream for facts with many consumers and replay, CDC with the outbox for row changes, and batch for large, latency-tolerant volume.
-->

---

# Integration topologies

| Topology | Fits | Risks |
| --- | --- | --- |
| Point-to-point | Few systems, stable interfaces | N x (N-1) connections |
| Hub-and-spoke / ESB | Heterogeneous legacy estates | Logic creeping into the bus |
| API gateway + BFF | Web, mobile, partner APIs | Gateway as monolith |
| Event backbone / mesh | Event-driven, multi-region | Topic sprawl, weak schemas |
| Service mesh | Large Kubernetes estates | Hidden retries |

Most organizations end up with a **hybrid**.

<!--
Protocols are per interaction; topology is for the landscape. The repo also covers API-led connectivity and data mesh.
Most organizations end up with a hybrid: a gateway at the edge, direct calls or a mesh inside a domain, an event backbone between domains, and CDC or batch toward the analytics plane.
A rule I hold for all of them: smart endpoints, dumb pipes. Brokers and gateways route, secure and observe. They should not hold business rules.
-->

---

# Defaults by boundary

| Boundary | Default |
| --- | --- |
| Public API for third parties | REST + OpenAPI, OAuth2, webhooks for events |
| Web and mobile front ends | REST or GraphQL via BFF; SSE or WebSockets for live data |
| Inside one bounded context | Direct calls (REST or gRPC) |
| Between bounded contexts | Integration events on a broker or log |
| Long-running processes | Workflow engine or saga orchestrator |
| Devices and edge | MQTT, bridged to a log |
| AI assistants and agents | MCP servers in front of existing APIs |

<!--
When I don't have a strong reason to deviate, these are my starting points by boundary. Each one has alternatives in the repo: GraphQL for data-rich public products, tRPC in full-stack TypeScript, NATS leaf nodes at the edge, A2A for agent-to-agent delegation.
Notice that the boundary, not the technology, is the row label. That's the whole idea of the talk in one table.
-->

---

# Failure modes decide the design

| Failure | Synchronous | Asynchronous |
| --- | --- | --- |
| Callee down | Caller fails; risk of cascade | Messages wait; consumers catch up |
| Callee slow | Threads pile up; timeouts needed | Lag grows; watch retention |
| Duplicate delivery | Retries double-apply without keys | Normal case; consumers dedupe |
| Out-of-order | Rare within one call | Expected across partitions |
| Poison message | Returns 4xx to caller | Blocks or loops; route to DLQ |
| Schema change | Clients break at runtime | Consumers break later, maybe on replay |

<!--
I design each integration by asking what happens when things go wrong.
The two columns fail differently. Synchronous failures are loud and immediate and can cascade. Asynchronous failures are quieter: lag, duplicates, out-of-order messages, a poison message blocking a partition.
Duplicate delivery is the normal case in async, not an edge case. That leads straight into the reliability patterns.
-->

---

# Reliability comes from patterns, not protocols

- **Transactional outbox**: business row and event row in one local transaction
- **Idempotent consumer**: dedupe key and side effect in one transaction
- **Retries** with exponential backoff and jitter, for idempotent operations only
- Timeouts, circuit breakers, bulkheads, DLQs with an owner and a replay procedure

Design for **at-least-once** plus idempotent consumers.

<!--
At-most-once loses messages. At-least-once duplicates them. Exactly-once exists only within bounded scopes, for example Kafka transactions between Kafka topics.
So the practical design is at-least-once delivery with idempotent consumers. The next slides show three of these patterns as code from the Java module in the repo. It uses Java 25, plain JDBC on in-memory H2 and JUnit 5, so make test runs without Docker or a broker.
-->

---

<!-- _class: smallcode -->

# Transactional outbox: no dual write

```java
    public String placeOrder(String customerId, long totalCents) throws SQLException {
        if (customerId == null || !CUSTOMER_ID.matcher(customerId).matches()) {
            throw new IllegalArgumentException("customerId must be 1-36 letters, digits or dashes");
        }
        String orderId = UUID.randomUUID().toString();
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            insertOrder(orderId, customerId, totalCents);
            insertOutboxRow(orderId, "OrderPlaced", """
                    {"orderId":"%s","customerId":"%s","totalCents":%d}"""
                    .formatted(orderId, customerId, totalCents));
            connection.commit();
            return orderId;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }
```

`examples/java-reliability`, `OrderService.java`

<!--
This is trimmed from the repo. The order and its OrderPlaced event go into the same local transaction. Either both are committed or neither is.
Writing to the database and then publishing to a broker without a transaction is the dual-write anti-pattern: a crash between the two loses the event or sends one for an order that never committed.
A relay then publishes the outbox rows. In production, I'd replace the polling relay with CDC, the Debezium outbox event router, where the platform supports it.
-->

---

<!-- _class: diagram -->

# Outbox and idempotent consumer, end to end

![h:450](diagrams/outbox-sequence.png)

<!--
Here is the whole flow. The order service commits the order and the outbox row together. The relay selects unpublished rows, publishes, waits for the ack, and marks them published.
If the relay crashes after publishing and before marking, the event goes out twice. That's why delivery is at-least-once, and why the consumer has to handle duplicates: it inserts the message ID and applies the side effect in one transaction, and a duplicate hits the primary key and is skipped.
-->

---

<!-- _class: midcode -->

# Idempotent consumer

```java
    public boolean consume(OutboxMessage message) throws SQLException {
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            if (!recordFirstDelivery(message.id())) {
                connection.rollback();
                return false;
            }
            handler.handle(connection, message);
            connection.commit();
            return true;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }
```

`examples/java-reliability`, `IdempotentConsumer.java`

<!--
Trimmed from the repo again. recordFirstDelivery inserts the message ID into a processed_messages table. If that insert hits the primary key, the message was already processed: roll back and return false.
The important detail is that the dedupe insert and the business side effect share one transaction. If they were separate, a crash between them would either lose the effect or block it forever.
-->

---

<!-- _class: midcode -->

# Retry with capped backoff and full jitter

```java
    /** Full jitter: a random delay between zero and min(cap, base * 2^attempt). */
    public Duration delay(int attempt) {
        long ceiling = Math.min(cap.toMillis(), base.toMillis() << Math.min(attempt, 30));
        return Duration.ofMillis(random.nextLong(ceiling + 1));
    }

    public <T> T call(Callable<T> operation) throws Exception {
        for (int attempt = 0; ; attempt++) {
            try {
                return operation.call();
            } catch (Exception e) {
                if (attempt + 1 >= maxAttempts) {
                    throw e;
                }
                sleeper.sleep(delay(attempt));
            }
        }
    }
```

Retry at **one layer** only, and only idempotent calls.

<!--
Trimmed from Retry.java in the repo. The delay grows exponentially up to a cap, and full jitter picks a random value between zero and that ceiling, so clients that failed together don't retry together.
The class comment says the rule I care most about: retry at one layer only. Retries stacked at every hop multiply load during an incident. That's the retry storm anti-pattern.
-->

---

<!-- _class: bigcode -->

# Contracts matter more than transport

```yaml
      parameters:
        - name: Idempotency-Key
          in: header
          required: true
          schema:
            type: string
            format: uuid
```

```yaml
channels:
  orderPlaced:
    address: orders.order-placed.v1
    messages:
      orderPlaced:
        $ref: "#/components/messages/OrderPlaced"
```

`orders.openapi.yaml` and `order-events.asyncapi.yaml` in `examples/contracts`

<!--
Two contracts from the repo, trimmed. The first is the OpenAPI edge API: placing an order requires an Idempotency-Key header and returns 202 Accepted. Reusing a key with a different body returns 409 with RFC 9457 problem details.
The second is the AsyncAPI 3.0 contract for the OrderPlaced integration event, keyed by order ID, and wrapped in a CloudEvents envelope.
Contract-first suits public, partner and cross-team APIs. Either way, enforce backward compatibility in CI: Buf breaking checks, OpenAPI diff, schema registry compatibility modes.
-->

---

<!-- _class: bigcode -->

# AI agents are a new consumer class

```json
{
  "name": "get_order_status",
  "description": "Read-only. Returns the status of one order that belongs to the signed-in user.",
  "inputSchema": {
    "type": "object",
    "properties": {
      "orderId": {
        "type": "string",
        "description": "Order identifier, for example order-42"
      }
    },
    "required": ["orderId"],
    "additionalProperties": false
  }
}
```

Coarse, task-oriented, **least-privilege** tools over existing APIs.

<!--
This is the full MCP tool definition from the repo. MCP uses JSON-RPC 2.0 over stdio locally or Streamable HTTP with SSE remotely, and tools are described with JSON Schema so clients discover them at runtime.
I treat agents as a new, untrusted consumer class. This tool is read-only, takes one argument, rejects extra properties, and only returns orders that belong to the signed-in user.
The risks are real: prompt injection through tool outputs, over-privileged tools, and tool sprawl. For agent-to-agent delegation, A2A is the protocol to watch, with an early ecosystem.
-->

---

# A reference architecture

![bg right:34% contain](diagrams/reference-architecture.png)

- Browser and mobile: REST or GraphQL through a gateway and BFF
- BFF to services: **gRPC**
- Order and outbox in one transaction, CDC or relay to **Kafka**
- Shipping, payments, analytics react to `OrderPlaced`
- **SSE** status to the customer, **signed webhooks** to partners
- AI assistant through an **MCP server**, scoped REST

<!--
This is the e-commerce composition from the repo, and it combines most of what we saw. REST or GraphQL at the edge, gRPC inside, the outbox feeding an event backbone, SSE for the UI, webhooks for marketplace partners, MCP for the assistant.
The same thinking applies to other domains. In an IoT telemetry platform, devices publish over MQTT 5 to a regional broker, a bridge forwards to Kafka, and dashboards subscribe over WebSockets. In a B2B SaaS platform, it's a public REST API with OAuth2, outbound webhooks following the Standard Webhooks spec, and nightly bulk exports.
-->

---

# Anti-patterns to call out

- **Distributed monolith**: every service must be up for anything to work
- **Shared database** as integration, and **dual writes** without outbox or CDC
- **Commands disguised as events**, and **CRUD event leakage**
- **Logic in the pipes**: business rules in the ESB or gateway
- **Retry storms**: retries at every layer during an incident
- **One protocol everywhere**

<!--
These are the anti-patterns I watch for. The distributed monolith is long synchronous chains, which is the availability math from earlier.
CRUD event leakage means publishing raw table changes as the public contract; publish domain-level events instead.
The repo lists a few more, like Kafka as a task queue for everything: low-volume work queues with per-message retries fit a queue better.
And the last one is where this talk started.
-->

---

# Record the decision in an ADR

- **Context**: three consumers now, analytics planned; answer in under one second
- **Options**: sync REST to each, a queue per consumer, an `OrderPlaced` event
- **Decision**: Kafka topic through a transactional outbox, keyed by order ID
- **Consequences**: seconds of lag, at-least-once with dedupe, per-consumer DLQ

The protocol is the **consequence** of the drivers, written down.

<!--
The repo has a filled-in ADR for the order example. An online store, three consumers owned by three teams deploying independently, a fourth planned, and the customer must get an answer in under one second.
The decision was the outbox plus an OrderPlaced integration event. The drivers: several consumers now and more later, no temporal coupling between checkout and fulfillment, replay for analytics, and per-order ordering.
The consequences section matters as much as the decision, including what would make us revisit it: a consumer needing a synchronous answer before checkout completes.
-->

---

# Wrapping up

1. Classify the interaction before naming a protocol
2. Rank quality attributes and coupling dimensions per interaction
3. Sync couples availability; async brings duplicates and ordering
4. Reliability comes from outbox, idempotency and disciplined retries
5. Contracts and ADRs keep integrations evolvable

There is no best protocol, only the best fit for a given interaction.

<!--
To sum up. Start from the interaction, not the technology. Weigh the drivers and the six kinds of coupling. Know how sync and async fail. Put the reliability patterns in place regardless of protocol. And write the contracts and the decision down.
-->

---

<!-- _class: lead -->
<!-- _footer: '' -->
<!-- _paginate: false -->

# Questions?

## Which interaction in your system would you classify differently today?

<!--
Thanks for listening. I'd love to hear which interaction in your own landscape you'd classify differently after this. Questions are welcome.
-->

---

<!-- _class: lead -->
<!-- _footer: '' -->
<!-- _paginate: false -->

# Thank you

## Contracts, ADR, diagrams, Java examples and slides

[github.com/wallaceespindola/integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared)

**Wallace Espindola**, Solution Architect
linkedin.com/in/wallaceespindola | github.com/wallaceespindola | speakerdeck.com/wallacese

<!--
Everything from this talk is in the repo: the context file with the full framework and protocol catalog, the contracts, the ADR, the diagrams, and the Java module with tests. You can find me on LinkedIn, GitHub and Speaker Deck.
-->

# Integration governance: contracts, ADRs and the CI gates that stop protocol sprawl

![Abstract ember-coloured ribbon of light trails crossing a dark sky, with the words "Govern contracts"](banner.jpg)

**TL;DR:** Protocol sprawl across many teams is mostly a governance problem. This proposal names an owner for every contract, uses an ADR as the gate for new styles and breaking changes and puts lint, breaking-change, schema registry and contract-test checks in CI.

Once an organization has more than a handful of teams, integration choices stop being made in one place. One team ships REST with OpenAPI, another adds gRPC for an internal query, a third starts publishing events to Kafka and somebody wires a partner in with webhooks. Each choice can be right for its interaction. The trouble starts later, when nobody can say who owns a given contract, which consumers depend on it, or whether a change merged on Tuesday will break a consumer that replays last month's events.

The decision itself (which style fits which interaction) is covered elsewhere in the series and in the [companion repository](https://github.com/wallaceespindola/integration-patterns-compared). This article covers the process around those decisions: who owns a contract, when an Architecture Decision Record (ADR) is required, which checks run in CI, how dead-letter queues are owned and replayed, how deprecation works and which metrics tell you the setup is healthy. It's a proposal built from the repo's decision framework and examples. I don't have adoption numbers from a live rollout, and I won't invent any.

## The model in one paragraph

Every integration contract (an OpenAPI file, a `.proto` package, an AsyncAPI document, an event schema) has exactly one owning team, usually the producer. Any pull request that touches a contract runs through the same CI gates: lint, a breaking-change check, a schema registry compatibility check and consumer-driven contract tests where the consumers are known. If the change is breaking, or if it introduces an integration style the organization doesn't run yet, it needs an ADR reviewed by the contract owner before it merges. After merge, the contract is published to a catalog. Failures at runtime land in a dead-letter queue (DLQ) with a named owner and a written replay procedure, and a short list of metrics (consumer lag, DLQ depth, error budgets) tells everyone whether it's working.

![Contract change flow: a pull request that changes a contract runs four CI gates in order (lint with Spectral and buf lint, breaking-change check with OpenAPI diff and buf breaking, schema registry compatibility BACKWARD, consumer contract tests with Pact); a breaking change or a new style then needs an ADR and review by the contract owner before merge and publish to the catalog](diagrams/contract-gates.png)

I'd keep the flow in the diagram dull. Most changes are additive, pass the gates and merge with no extra ceremony, and only a breaking change or a new style takes the ADR path.

## Who owns what

Governance gets vague fast when ownership is implied. I'd write the roles down, per contract, in the catalog entry.

- **Contract owner:** the producing team. It owns the schema, its compatibility mode, its version and its deprecation dates. For an event topic it also owns the topic name and partition key. Changing the key breaks per-key ordering, and renaming the topic strands every subscribed consumer.
- **Consumer teams:** they own their consumers, their contract tests against the producer, their DLQ and the replay of whatever lands there. They don't own the producer's schema, but they get a say in breaking changes through the contract tests and the ADR review.
- **Platform team:** it runs the shared infrastructure (broker, gateway, schema registry, catalog) as a product. The repo's context file is blunt about the broker: it "becomes a tier-0 platform", so its operations, security and disaster recovery need planning like any other product.
- **Architecture reviewers:** a small group that reviews ADRs for new integration styles. They don't approve routine schema changes.

The repo's example ADR shows the ownership split for one event. Here are its consequences, trimmed from the repo (`docs/adr/ADR-001-order-placed-events.md`):

```markdown
## Consequences

- Consumers see the order seconds later, not instantly. The UI shows "processing" until fulfillment confirms.
- Delivery is at-least-once. Every consumer dedupes on the event ID (idempotent consumer).
- The order domain owns the topic, its schema and its compatibility mode (`BACKWARD`).
- Failed messages go to a per-consumer DLQ owned by the consuming team, with a documented replay procedure.
- Revisit if a consumer needs a synchronous answer before checkout completes (for example, stock reservation).
```

Two lines in that list carry most of the governance. The producer owns the schema and its compatibility mode, and each consumer owns its own DLQ. If the DLQ belongs to "the platform", nobody on the consuming side feels responsible for draining it, and failed messages sit there until retention removes them.

## ADRs as the gate for new styles and breaking changes

An ADR for every field added to a schema would bury the process in paperwork. So I'd require one in exactly two cases:

1. **A new integration style** for the organization or for a domain: the first gRPC service, the first MQTT bridge, the first MCP server in front of an internal API, the first webhook offered to partners.
2. **A breaking change** to a published contract: removing or renaming a field, changing a type, changing a topic's partition key, moving a consumer from a synchronous call to an event.

The repo's ADR template is short on purpose. It asks for the context (consumers, volume, latency budget, consistency need, trust boundary, team capabilities), the options considered (I'd require at least two), the decision with its drivers and the consequences: coupling introduced, failure modes, operational cost, security model, migration path and what would make you revisit. The last item is the one I'd insist on. "Revisit if a consumer needs a synchronous answer before checkout completes" is a concrete trigger. Without it, an ADR records the choice and leaves a future reader guessing when it stopped being valid.

I prefer an ADR over a ticket or a chat thread because the context file treats protocols as the consequence of decisions about coupling (temporal, location, format, semantic, platform, deployment), consistency and failure modes. Those reasons get lost when a team copies "we use Kafka for this" without the context that justified it. The ADR is also the natural place to fight the anti-pattern the context calls "one protocol everywhere": forcing REST, gRPC or Kafka on every interaction regardless of fit. A new style has to argue for itself, and so does the old one when it's being reused somewhere it doesn't fit.

## The CI gates

The gates do the routine work so humans only look at the interesting cases. The context file states the principle in one line: whether a team works contract-first or code-first, "enforce backward compatibility in CI (Buf breaking checks, OpenAPI diff, schema registry compatibility modes) and use consumer-driven contract tests (Pact, Spring Cloud Contract) where consumers are known."

### Lint

Linting catches style drift before anyone argues about it: naming, missing descriptions, missing error responses, Protobuf package naming. For OpenAPI and AsyncAPI, [Spectral](https://github.com/stoplightio/spectral) is a common choice. For Protobuf, `buf lint` is part of [Buf](https://buf.build/docs/). Lint rules are the cheapest governance you'll ever run, so keep them in a shared ruleset that the platform team owns and every repo pulls in.

### Breaking-change checks

This is the gate that pays for itself first. Protobuf makes it concrete, because safe evolution is written into the schema. Here is the response message, trimmed from the repo's `examples/contracts/inventory.proto`:

```protobuf
message CheckStockResponse {
  bool available = 1;
  int32 on_hand = 2;
  // Field 3 was removed. Never reuse its number.
  reserved 3;
  reserved "warehouse_code";
}
```

The `reserved` lines do the governance work here. A later change that reuses field 3 or the name `warehouse_code` would let an old client decode new bytes into the wrong field. [Buf's breaking-change detection](https://buf.build/docs/breaking/) compares the proposed schema against a previous version and fails the build on that kind of change. In CI it's one command against the main branch:

```bash
buf breaking --against '.git#branch=main'
```

REST contracts get the same treatment with an OpenAPI diff. With [oasdiff](https://github.com/oasdiff/oasdiff/blob/main/docs/BREAKING-CHANGES.md), `--fail-on ERR` makes the command exit with code 1 when it finds a breaking change, which is what a pipeline needs (the first file is the contract from the main branch, the second the proposed one):

```bash
oasdiff breaking --fail-on ERR base/orders.openapi.yaml examples/contracts/orders.openapi.yaml
```

A failing check sends the change down the ADR path, and the contract gets a new version. The repo's versioning rule is to prefer additive, backward-compatible changes and tolerant readers, and version only on breaking changes (URI or header versions for REST, a new package or service for Protobuf, field deprecation for GraphQL, a new event type or schema version for events).

### Schema registry compatibility

Event contracts have a property request/response contracts don't: consumers can read old data long after it was written. The failure-mode table in the context file puts it plainly. A schema change breaks synchronous clients at runtime, while asynchronous consumers break later, "possibly on replay". That's why the registry check matters even when today's consumers look fine.

The repo's recommendation is to set the compatibility mode to `BACKWARD` or stricter. [Confluent's Schema Registry docs](https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html) define it: "`BACKWARD` compatibility means that consumers using the new schema can read data produced with the last schema." It's also that registry's default. The operational consequence is easy to miss: with `BACKWARD`, you upgrade consumers before producers. Put that order in the producer's runbook, not just in someone's head.

The contract itself lives next to the code. Here is the message definition, trimmed from the repo's `examples/contracts/order-events.asyncapi.yaml`:

```yaml
components:
  messages:
    OrderPlaced:
      contentType: application/cloudevents+json
      payload:
        type: object
        required: [orderId, customerId, totalCents]
        properties:
          orderId:
            type: string
            description: Partition key. Order is guaranteed per order, not across orders.
          customerId:
            type: string
          totalCents:
            type: integer
```

The `required` list is what the registry check protects. The `description` on `orderId` is governance too: it records the partition key and the ordering guarantee in the contract, so a consumer team doesn't have to ask.

### Consumer-driven contract tests

Compatibility checks prove the schema is structurally safe. They don't prove that the shipping consumer still gets the field it actually reads. Consumer-driven contract tests (Pact, Spring Cloud Contract) close that gap where consumers are known: each consumer publishes what it relies on, and the producer's build verifies against it. Before deploying, Pact's broker answers the question the [can-i-deploy docs](https://docs.pact.io/pact_broker/can_i_deploy) frame as whether "the version you're about to deploy is compatible with the versions of the other apps":

```bash
pact-broker can-i-deploy --pacticipant shipping-consumer --version "$GIT_SHA" --to-environment production
```

Note the limit in the context file's wording: "where consumers are known". A public API with unknown third-party clients can't collect their contracts. There, the breaking-change check and the deprecation policy have to carry the load.

## Catalogs: where contracts become findable

A gate that merges a contract nobody can find has only done half the job. The context file lists the options: API and event catalogs (Backstage, API portals, AsyncAPI docs) with ownership per contract. I'd treat the catalog entry as the record of four things: the owner, the current version and compatibility mode, the known consumers, and the deprecation dates if any.

Topic names help here too. The repo's event goes to `orders.order-placed.v1`: domain, event and major version in the name. When the schema needs a breaking change, a `v2` topic runs next to `v1` while consumers migrate, and the catalog shows both. That's cheaper than explaining in a chat thread why `orders-new-final` exists. The context file names the risk this prevents for event backbones in particular: "topic sprawl, weak schema governance".

![Two people sketching boxes, arrows and notes on a whiteboard during a design review](images/whiteboard-design-review.jpg)

*Photo by [Kaleidico](https://unsplash.com/@kaleidico) on [Unsplash](https://unsplash.com/photos/two-people-drawing-on-whiteboard-26MJGnCM0Wc)*

## Deprecation policy with dates

The context file's rule is short: "Publish a deprecation policy with dates." Dates give consumer teams something to put in their own plans.

The mechanics follow the expand-and-contract pattern from the repo's migration section: add the new field, migrate consumers, remove the old field. For stored events, add upcasting so old events read as the new shape. In a governed process, each step has an owner and a gate:

1. **Expand:** the contract owner adds the new field or the new version. CI passes because the change is additive.
2. **Announce:** the catalog entry gets a deprecation date for the old field or version, and the known consumers get notified.
3. **Migrate:** consumer teams move over. Contract tests show who still reads the old field.
4. **Contract:** after the date, the owner removes the old field (with a `reserved` line in Protobuf), which is a breaking change and therefore goes through the ADR path.

The policy also covers protocol migrations. Transcoding at the edge (gRPC to REST via Envoy or Connect, SOAP to REST via Camel) lets producers and consumers move independently, so a deprecation doesn't force every team to switch on the same day.

## DLQ ownership and replay procedures

The resilience item in the context file's non-functional checklist ends with a phrase I'd put in every integration standard: "DLQs with an owner and a replay procedure." Without both, a DLQ just collects messages nobody looks at.

Replay is only safe if consumers are idempotent, and you get that at design time, long before anyone opens a runbook. Delivery is at-least-once whenever a relay can crash between publishing and marking a row as published, as the outbox sequence shows:

![Transactional outbox sequence: the order service writes the order and an outbox row in one local transaction, a relay or CDC publishes the row and marks it published, a crash before marking means the event goes out twice, and the shipping consumer inserts the processed message ID with its side effect in one transaction so a duplicate hits a primary key violation and is skipped](diagrams/outbox-sequence.png)

Here is the consumer side, trimmed from the repo's `IdempotentConsumer.java`:

```java
    /** Returns true if the message was processed now, false if it was a duplicate. */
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

The dedupe insert and the side effect commit together, so a replayed message that was already processed is skipped instead of applied twice. That's what makes a replay procedure something an on-call engineer can run without fear. The module's tests run with `make test` (plain JDBC on in-memory H2, no broker needed).

A replay procedure, written per consumer and linked from the catalog entry, should answer at least these questions:

- **Who decides:** the consuming team that owns the DLQ, not the platform team.
- **What gets fixed first:** the cause (a bad deploy, a missing reference record, a schema mismatch) before anything is replayed. Otherwise the messages go straight back.
- **How it's replayed:** to the original topic or a retry topic, at a limited rate, so the replay doesn't turn into a retry storm.
- **What happens to poison messages:** the ones that will never succeed are recorded and discarded deliberately, with a note of who decided.

The rate limit matters because of another anti-pattern on the repo's list: retry storms, where retries at every layer multiply load during an incident. The repo's advice is to retry at one layer with budgets, and only for idempotent operations, using exponential backoff with jitter.

## Metrics that tell you it's working

The context file names three integration metrics as first-class: consumer lag, DLQ depth and error budgets. I'd add them to every catalog entry's dashboard, with the owner as the alert recipient.

- **Consumer lag:** how far a consumer is behind the head of the log. Growing lag is the asynchronous version of a slow callee: autoscale consumers and watch retention, because data that ages out before it's consumed is gone.
- **DLQ depth:** a non-zero depth that doesn't go down means the replay procedure isn't being followed. It's the clearest signal that ownership is only on paper.
- **Error budgets:** I'd set them per contract, for the synchronous paths. They turn "the dependency is flaky" into a number the producer and consumer can both read.

Error budgets also make one piece of arithmetic visible. Availability multiplies across synchronous chains: if a request depends on five services at 99.9% each, the chain's ceiling is about 99.5%. That's a strong argument in an ADR review for an asynchronous boundary, since asynchronous boundaries break the multiplication. Traces help connect the numbers to causes: the checklist calls for OpenTelemetry context propagated through HTTP headers, gRPC metadata and message headers, plus correlation IDs on events.

For the process itself, I'd watch a few signals without fixed targets: how often the breaking-change gate fails (and whether those failures turn into ADRs or into bypasses), how many contracts in the catalog have no owner, and how long deprecated versions stay alive after their dates. I don't have baselines to share for any of these. They're the questions I'd want answered after a quarter.

## Trade-offs and where it doesn't pay off

This process has a cost, and it isn't the right fit everywhere.

- **Inside a single team:** code-first is acceptable there, as the context file notes. A team that owns both sides of an interface doesn't need an ADR to change it. Keep the gates light and save the ceremony for contracts that cross team boundaries.
- **Gates slow down merges:** every check adds pipeline time and a new way to fail. Shared rulesets and a fast path for additive changes keep that cost low, but it isn't zero.
- **Contract tests need known consumers:** for public APIs with unknown clients, Pact can't help. Breaking-change checks and dated deprecation do the work there.
- **Central review can become a bottleneck:** the same risk the context file names for an ESB with business logic, a "bottleneck team and a single point of change". Keep the architecture reviewers out of routine schema changes, or they'll become the queue everyone routes around.
- **The registry and catalog are platforms to run:** like a self-hosted broker, they need upgrades, capacity and security. If the organization can't staff that, start with managed offerings and a catalog that's just Markdown in a repo.

My rule of thumb is to govern contracts in proportion to how many teams depend on them. A contract with one consumer in the same team needs no ADR, while one with many consumers across domains gets the full gates.

## Takeaways

- Name one owning team per contract, usually the producer, and record it in the catalog with the compatibility mode and deprecation dates.
- Require an ADR only for new integration styles and breaking changes, and make every ADR say what would trigger a revisit.
- Run lint, breaking-change checks (`buf breaking`, OpenAPI diff), schema registry compatibility (`BACKWARD` or stricter) and consumer-driven contract tests in CI on every contract change.
- Give every DLQ an owner on the consuming side and a written replay procedure, and design consumers to be idempotent so replay is safe.
- Watch consumer lag, DLQ depth and error budgets per contract, and route the alerts to the owner.

The contracts, the ADR, the Java reliability module and the diagrams are all in the [companion repo](https://github.com/wallaceespindola/integration-patterns-compared). Fork it and adapt the gates and the ownership rules to your own organization.

How do your teams govern integration contracts today? I'm curious whether others gate breaking changes with ADRs or rely on CI checks alone. Let me know in the comments.

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

<!--
DZone submission metadata
TL;DR: Stop protocol sprawl with governance: one owner per contract, ADRs for new styles and breaking changes, and compatibility gates in CI.
Article type: Analysis
Summary (meta description): A governance proposal for integration contracts across teams: ownership, ADR gates, CI compatibility checks, catalogs, DLQ replay and metrics.
Primary zone: Software Design and Architecture. Additional zones: Microservices, DevOps, Integration.
Tags: integration-patterns, api-governance, schema-registry, contract-testing, microservices
-->

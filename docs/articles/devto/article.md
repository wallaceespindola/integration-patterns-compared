---
title: "Pick the integration style per interaction, not per system: an ADR-first workflow"
published: false
description: "One e-commerce order, four interactions: the ADR, OpenAPI, AsyncAPI, CloudEvents and Protobuf contracts, then the outbox and idempotent consumer in Java."
tags: architecture, microservices, api, java
---

![Banner: a twisting ribbon of teal and green light trails crossing a dark sky, with the words "Decide per interaction"](banner.png)

*By Wallace Espindola, Solution Architect ([GitHub](https://github.com/wallaceespindola/), [LinkedIn](https://www.linkedin.com/in/wallaceespindola/))*

**TL;DR:** Pick an integration style for each interaction, not once for the whole system, and write the choice down. This walkthrough adds an ADR, three contracts and a tested outbox plus idempotent consumer to a repo, using one e-commerce order from checkout to fulfillment.

A customer clicks "Place order" in an online store. That single click starts several conversations between systems. The browser needs a quick answer. Fulfillment, billing and customer notifications all need to know the order exists, and analytics will want the same data next quarter. Somewhere in between, a service checks stock with another service in the same domain.

These are different interactions with different needs, yet a lot of codebases pick one protocol and use it for all of them. REST everywhere, or Kafka everywhere. It works until a consumer goes down and checkout goes down with it, or until a command gets published as an "event" and nobody knows who is supposed to act on it.

So I'd rather decide per interaction and leave a trail in the repo. Everything below lives in [integration-patterns-compared on GitHub](https://github.com/wallaceespindola/integration-patterns-compared). This article covers the hands-on part: the files you add to a repo to make an integration decision explicit, and the code that keeps it reliable. The broader catalog of protocols (GraphQL, MQTT, NATS, MCP and the rest) is in `docs/context.md`, and I won't repeat it here.

## Classify the interaction before you name a protocol

Before anyone types "Kafka" or "gRPC" into a design doc, answer a few plain questions about the interaction itself. Does the caller need the answer to continue? Who is the consumer: a browser, a partner, an internal service, an AI agent? Is it a query, a command or an event? One consumer, or many now and more later? The repo condenses these into a flow:

![Decision flow: start from a new interaction, ask whether the caller needs the answer to continue; if yes, pick by consumer (REST plus OpenAPI for partners or public, gRPC or Connect RPC for internal services, GraphQL via a BFF for many UI screens, an MCP server for AI agents); if no, check for push to a browser (SSE or WebSockets) or another company (signed webhooks), then one consumer (message queue) versus many with replay (event streaming), and finally CDC plus outbox or batch for data](diagrams/decision-flow.png)

Run the store's order through it and you get three different answers:

- **Placing the order:** the customer waits, but only for "we got it". Fulfillment can start seconds later. That is the hybrid the repo's context file describes: accept synchronously with `202 Accepted`, process asynchronously.
- **Telling everyone the order exists:** nobody waits, there are three consumers today and a fourth planned, and the analytics team wants replay. That is event streaming.
- **Checking stock inside the domain:** an internal, latency-sensitive query between services. That is gRPC.

Marketplace partners who want to hear about orders would be a fourth interaction (signed webhooks), and the repo has a Standard Webhooks verifier for it. I'll stay with the first three here.

The availability argument is worth having in your head when someone proposes plain synchronous calls for everything. If a request depends on five services at 99.9% each, the chain's ceiling is about 99.5%. An asynchronous boundary breaks that multiplication, which is the main reason checkout shouldn't call fulfillment, billing and notifications directly.

## File 1: the ADR, before any code

The first file you add is `docs/adr/ADR-001-order-placed-events.md`. It follows the template in section 1.12 of `docs/context.md`: context, options considered, decision, consequences. The context section states the numbers the decision rests on (an example peak of about 2,000 orders an hour, a one-second answer for the customer, three consuming teams that deploy independently, a managed Kafka cluster the team already runs).

Three options are on the table: synchronous REST calls to each consumer, a queue with one command per consumer, or an `OrderPlaced` integration event on a Kafka topic, published through a transactional outbox. Here's the decision and its consequences, trimmed from the ADR in the repo:

```markdown
one local transaction, and a relay publishes `OrderPlaced` to `orders.order-placed.v1`, keyed by order ID. The
contract is `examples/contracts/order-events.asyncapi.yaml`, wrapped in a CloudEvents envelope.

Drivers: several consumers now and more later (pub/sub), no temporal coupling between checkout and fulfillment,
replay for the analytics consumer, and per-order ordering.

## Consequences

- Consumers see the order seconds later, not instantly. The UI shows "processing" until fulfillment confirms.
- Delivery is at-least-once. Every consumer dedupes on the event ID (idempotent consumer).
- The order domain owns the topic, its schema and its compatibility mode (`BACKWARD`).
- Failed messages go to a per-consumer DLQ owned by the consuming team, with a documented replay procedure.
- Revisit if a consumer needs a synchronous answer before checkout completes (for example, stock reservation).
```

Two things in there do most of the work. The drivers line says *why* option 3 won, in terms someone can argue with later: several consumers, no temporal coupling, replay, per-order ordering. And the last bullet says when to throw the decision away. If stock reservation ever has to block checkout, this ADR is the one to reopen, and the next engineer doesn't have to reverse-engineer what you were thinking.

The consequences list is also a to-do list. "Processing" in the UI, idempotent consumers, a `BACKWARD` compatibility mode, a DLQ per consumer with an owner. Most of them come back later in this article as a contract, a class or a test.

## File 2: the edge contract, with an idempotency key

The customer-facing interaction gets an OpenAPI contract in `examples/contracts/orders.openapi.yaml`. Here's the `paths` block, trimmed from the repo:

```yaml
paths:
  /orders:
    post:
      operationId: placeOrder
      parameters:
        - name: Idempotency-Key
          in: header
          required: true
          schema:
            type: string
            format: uuid
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/PlaceOrder"
      responses:
        "202":
          description: Accepted. Poll the Location URL or subscribe to order events.
          headers:
            Location:
              schema:
                type: string
        "409":
          description: Same Idempotency-Key reused with a different body.
          content:
            application/problem+json:
              schema:
                $ref: "#/components/schemas/Problem"
```

Three choices in a few lines:

1. **`Idempotency-Key` is required.** A mobile client on a bad network will retry `POST /orders`. Without a key, a retry can place the order twice. With it, the server can tell a retry from a new order.
2. **The success code is `202`, not `201`.** The order is accepted but not finished yet. The `Location` header points to a status resource the client can poll, or it can subscribe to order events.
3. **Reusing a key with a different body is a `409`** with an `application/problem+json` body, the RFC 9457 Problem Details format. Same key, different payload is a client bug, and the client should hear about it in a standard shape.

That covers the ADR's first consequence at the API: the customer gets an answer fast, and the UI shows "processing" until fulfillment confirms.

## File 3: the event contract, AsyncAPI plus CloudEvents

The second interaction, telling the rest of the business that an order exists, gets its own contract: `examples/contracts/order-events.asyncapi.yaml`. The channel address is `orders.order-placed.v1`, the version sits in the topic name, and the message is described like this (trimmed from the repo):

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

The description on `orderId` is the line I'd want every consumer team to read. Order is guaranteed per order, not across orders. Global ordering doesn't scale, so you pick the entity whose order matters, partition by it, and accept no ordering across entities. If billing assumes it sees orders in global sequence, the contract has already told them not to.

The `contentType` says the message travels in a CloudEvents envelope. Here's the same event as it would appear on the wire, from `examples/contracts/order-placed.cloudevent.json`:

```json
{
  "specversion": "1.0",
  "type": "com.example.orders.order-placed.v1",
  "source": "/orders",
  "id": "5f1c7a52-9a1e-4e83-8a0e-2a1f3c0f9b11",
  "time": "2026-12-01T10:15:00Z",
  "subject": "order-42",
  "datacontenttype": "application/json",
  "data": {
    "orderId": "order-42",
    "customerId": "customer-7",
    "totalCents": 4990
  }
}
```

The envelope gives every event the same metadata, whatever the broker. Three attributes matter for the rest of this walkthrough. `id` is what consumers dedupe on (the ADR says so). `subject` carries the order, which lines up with the partition key. And `type` carries the version again, so a breaking change becomes a new event type, not a silent change to this one.

Notice that the payload is a fact: an order was placed. It doesn't say "please create a shipment". A "PleaseSendEmail" event is a command in disguise, and the moment you publish one you've coupled the publisher to a specific reaction. Fulfillment, billing and notifications each decide what `OrderPlaced` means for them.

## File 4: the internal query, and the field numbers you never reuse

The stock check stays synchronous, inside the domain, over gRPC. Here's `examples/contracts/inventory.proto` in full:

```protobuf
syntax = "proto3";

package inventory.v1;

// Internal, latency-sensitive query between services in the same domain.
service InventoryService {
  rpc CheckStock(CheckStockRequest) returns (CheckStockResponse);
}

message CheckStockRequest {
  string sku = 1;
  int32 quantity = 2;
}

message CheckStockResponse {
  bool available = 1;
  int32 on_hand = 2;
  // Field 3 was removed. Never reuse its number.
  reserved 3;
  reserved "warehouse_code";
}
```

The interesting lines are the two `reserved` statements. Field 3 used to exist and was removed. Reserving the number and the name stops someone from adding a new field 3 later, which old clients would happily decode as the old field. Protobuf evolves safely only with that discipline, and `reserved` turns it from a convention into a compiler error.

Put a [Buf](https://buf.build) breaking-change check in CI and it catches that kind of change on the pull request, the same way an OpenAPI diff or a schema registry compatibility mode guards the other two contracts. The repo's `contract-gates` diagram lines those gates up, with an ADR and a review by the contract owner whenever a change is breaking.

![Laptop showing code in an editor on a wooden desk beside a coffee mug, a plant and a notebook](images/laptop-code-desk.jpg)

*Photo by [Daniil Komov](https://unsplash.com/@dkomow) on [Unsplash](https://unsplash.com/photos/laptop-with-code-on-screen-coffee-mug-and-plant-EEiC66E6314)*

## File 5: the outbox, so the order and the event commit together

Now the code that keeps the ADR honest. The obvious implementation of "save the order, then publish `OrderPlaced`" is two writes to two systems. If the process dies between them, you have an order nobody hears about, or an event about an order that was rolled back. That's the dual-write problem, and it's on the anti-pattern list in `docs/context.md` for a reason.

The transactional outbox fixes it by making the event a row in the same database as the order. Here's `placeOrder`, trimmed from `OrderService.java` in `examples/java-reliability`:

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

One local transaction, two inserts, one commit. Either both rows exist or neither does. The `catch` rolls back and rethrows, and the `finally` puts the connection's auto-commit mode back the way it found it. The payload in the outbox row is the same shape as the AsyncAPI payload: `orderId`, `customerId`, `totalCents`.

Here's how the whole path fits together, from the order service to the shipping consumer:

![Sequence diagram of the transactional outbox: the order service begins a transaction, inserts the order and an OrderPlaced outbox row, and commits; the outbox relay (or CDC) selects unpublished rows, publishes to the broker topic, waits for the ack and marks the row published; a crash before marking means the event goes out twice; the shipping consumer inserts the processed message ID and applies its side effect in one transaction, and a duplicate hits a primary key violation and is skipped](diagrams/outbox-sequence.png)

## The relay, and why delivery is at-least-once

Something has to move outbox rows to the broker. The repo uses a small polling relay. Here's its `relay` method, trimmed from `OutboxRelay.java`:

```java
    /** Publishes up to batchSize rows and returns how many went out; stops at the first failure to keep order. */
    public int relay(int batchSize) throws SQLException {
        int published = 0;
        for (OutboxMessage message : pending(batchSize)) {
            try {
                publisher.publish(message);
            } catch (Exception e) {
                return published;
            }
            markPublished(message.id());
            published++;
        }
        return published;
    }
```

It reads unpublished rows in creation order, publishes each one, and marks it published only after the broker call returns. On the first failure it stops, so a later row can't overtake an earlier one.

Look at the gap between `publisher.publish(message)` and `markPublished(message.id())`. If the relay crashes right there, the broker has the event and the row still looks unpublished. The next run sends it again. You can't fix that in the relay, because it's the delivery guarantee: at-least-once. The ADR wrote it down as a consequence, and the consumer is where you pay for it.

In production you can replace this poller with CDC (the Debezium outbox event router reads the outbox table from the transaction log) when your database and platform support it. The guarantee stays at-least-once either way.

## File 6: the idempotent consumer

Each consuming team handles duplicates on its own side. The pattern in the repo records the message ID and applies the side effect in the same local transaction, on the consumer's own database. Here's `consume` and its helper, trimmed from `IdempotentConsumer.java`:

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

    private boolean recordFirstDelivery(String messageId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO processed_messages (message_id, processed_at) VALUES (?, ?)")) {
            insert.setString(1, messageId);
            insert.setTimestamp(2, Timestamp.from(clock.instant()));
            insert.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException duplicate) {
            return false;
        }
    }
```

The `processed_messages` table has the message ID as its primary key. The first delivery inserts it, runs the handler (in the test, inserting a `PENDING` shipment) and commits both. A redelivery hits the primary key, `recordFirstDelivery` returns `false`, and the consumer rolls back and skips. If the handler itself fails, the whole transaction rolls back, so the message isn't marked as processed and the next delivery tries again.

The dedupe key is the event ID, not the order ID. One order can produce more than one event over its life, and you don't want the second one dropped as a "duplicate". So whatever publisher you plug into the relay should carry the outbox row's `id` through as the event ID (in the CloudEvents envelope, that's `id`).

## Run it yourself

The Java module uses Java 25, plain JDBC on in-memory H2 and JUnit 5, so you need no Docker and no broker. From the repo root:

```bash
make test
```

That runs `mvn -B verify` in `examples/java-reliability`. The tests are named after the guarantees they pin down, which makes them a decent checklist on their own:

- `orderAndEventCommitTogether`: one order row and one outbox row after `placeOrder`.
- `failedTransactionLeavesNoOrphanEvent`: a failing outbox insert leaves no order behind either.
- `relayPublishesOnceThenMarksRows` and `brokerFailureKeepsRowForNextRun`: rows go out once, and a broker failure keeps them for the next run.
- `duplicateDeliveryIsSkipped` and `failedHandlerDoesNotMarkMessageProcessed`: one shipment per message, and a failed handler can be retried.

The same module has `Retry.java` (capped exponential backoff with full jitter, for idempotent calls only) and `WebhookSignature.java` (Standard Webhooks HMAC-SHA256 verification) if your next interaction is the partner one.

## Where this doesn't pay off

An ADR, two contract languages and an outbox are a lot of ceremony for some situations, and I'd skip parts of it.

- **One team, one deployable:** code-first is fine inside a single team. Contract-first earns its place on public, partner and cross-team boundaries.
- **A broker nobody can run:** a broker you can't operate at 3am is worse than a simpler synchronous design. If there's no managed option and no one to own the platform, a queue-free design with timeouts may be the honest choice, and the ADR should say so.
- **Strong consistency the business won't give up:** if the customer must not get an answer until stock is reserved, the event-driven path is wrong for that step. The ADR already names that as its "revisit if" condition.
- **The lag is visible:** consumers see the order seconds later. If the product can't live with a "processing" state in the UI, sort that out before you build the outbox.

## Things that will trip you up

**Retrying at every layer.** Gateway, client library and service all retrying the same call multiply load during an incident. Retry at one layer, with a budget, and only for idempotent operations.

**Publishing raw table changes.** If you use CDC, point it at the outbox table, not at `orders`. Otherwise your table schema becomes the public contract and every column rename breaks a consumer.

**A DLQ with no owner.** The ADR puts a dead-letter queue per consumer and gives it to the consuming team, with a replay procedure. A DLQ that nobody watches is a slow way of losing messages.

**Forgetting the compatibility mode.** The order domain owns the topic, its schema and the `BACKWARD` compatibility setting. Set it in the registry when you create the topic, not after the first consumer breaks on replay.

## Recap

- Classify each interaction first (who waits, who consumes, query, command or event), and let that pick the style.
- Write the choice down in an ADR with drivers, consequences and a "revisit if" line.
- Give each interaction its contract: OpenAPI with `Idempotency-Key` and `202` at the edge, AsyncAPI plus CloudEvents for the event, Protobuf with `reserved` fields inside.
- Commit the order and the outbox row in one transaction, accept at-least-once delivery, and dedupe on the event ID in every consumer.

## Try it yourself

Clone [the repo](https://github.com/wallaceespindola/integration-patterns-compared), run `make test`, then copy `docs/adr/ADR-001-order-placed-events.md` next to your own code and fill it in for one interaction you already have in production. You'll find out quickly whether the drivers you'd write down match the protocol you're actually using.

How does your team record integration choices today: ADRs, a wiki page, or the code itself? I'd like to hear in the comments.

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

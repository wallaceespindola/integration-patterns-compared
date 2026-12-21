---
author: Wallace Espindola
email: wallace.espindola@gmail.com
linkedin: https://www.linkedin.com/in/wallaceespindola/
github: https://github.com/wallaceespindola/
description: A solution architect's comparison of synchronous REST, a command queue and an event log with an outbox for one checkout interaction, judged on coupling, failure modes, consistency, ordering, operability and contract ownership.
---

# Sync, queue or event log: how I compare integration options for one interaction

![Banner with the words "One interaction" over twisting ribbons of blue and teal light crossing a dark violet sky](banner.png)

Wallace Espindola, Solution Architect ([GitHub](https://github.com/wallaceespindola/), [LinkedIn](https://www.linkedin.com/in/wallaceespindola/))

**TL;DR:** For a checkout that must tell fulfillment, billing and notifications about a new order, I'd publish one `OrderPlaced` event through a transactional outbox. Synchronous calls tie checkout to three other services, and commands on a queue make the order service know every consumer. Sync still wins when the user waits for the answer.

An online store accepts an order. Three other parts of the system need to know about it: fulfillment has to pick and ship, billing has to charge, and customer notifications has to send the confirmation. Each of those is owned by a different team and deploys on its own schedule. An analytics consumer is already on the roadmap.

That's one interaction, and the protocol debate about it usually starts too early. So here I take that single interaction, compare three ways to build it on the same set of design criteria, and say which one I'd pick and where that choice stops being right. The scenario, the contracts and a small tested Java module are in the [integration-patterns-compared repository](https://github.com/wallaceespindola/integration-patterns-compared).

## The questions before the options

Before naming any technology, I ask questions about the interaction itself. Does the caller need the answer to continue? Is the message a query, a command or an event? How many consumers are there now, and how many in two years? Which consistency does the business accept? Must order be preserved, and per what key? Who owns the contract? What can the team operate at 3am?

For checkout, the answers are fairly clear. The customer needs to know the order was accepted, not to wait for packing or the confirmation email. There are three consumers now and at least four soon. The business accepts that fulfillment starts a few seconds later. Order matters per order (an update shouldn't overtake its creation), not across all orders.

The repo has a filled-in ADR for exactly this case. Here are its three options, trimmed from the repo:

```markdown
1. Synchronous REST calls from the order service to each consumer.
2. A message queue with one command per consumer.
3. An `OrderPlaced` integration event on a Kafka topic, published through a transactional outbox.
```

The ADR's context also sets the constraints: the customer gets an answer in under one second, consumers are owned by three teams, and the team already runs a managed Kafka cluster.

## The criteria I compare on

These are the six I use for this interaction:

- **Coupling:** temporal (must both sides be up at the same time?), location (does the caller know where the callee lives?) and semantic (does the caller know what the callee will do?).
- **Failure modes:** what happens when a consumer is down, and when it's slow.
- **Consistency:** what the customer sees, and when.
- **Ordering:** which order is guaranteed, and per which key.
- **Operability:** what the team has to run, monitor and recover.
- **Contract ownership:** who defines the message, and who has to change when it changes.

## Option 1: synchronous REST calls

The order service calls fulfillment, billing and notifications in turn, then answers the customer. It's the easiest to write and debug.

The trouble shows up in coupling and failure modes. Coupling is tight on all three dimensions: every consumer must be up at checkout time, the order service knows their URLs, and it knows what each one does. When one consumer is down, checkout fails or has to degrade, with a risk of cascade. When one is slow, threads and connections pile up in the order service, so every call needs a timeout. Retries without idempotency keys can charge twice.

Availability multiplies across a synchronous chain. If a request depends on five services at 99.9% each, the chain's ceiling is about 99.5%. The diagram below shows the difference an asynchronous boundary makes.

![Two flows side by side: a synchronous chain from client through five services at 99.9% each with a ceiling of about 99.5%, and an async flow where the client only depends on service A while B, C and D read from a broker later](diagrams/sync-vs-async.png)

Consistency is the one strong point: when the call returns, all three systems have the order. Ordering is rarely a problem within one call. Contract ownership is spread out: the order service depends on three APIs owned by three teams. Adding analytics means changing and redeploying the order service.

## Option 2: a queue with one command per consumer

The order service puts three commands on a broker, one per consumer. Temporal coupling is gone. If billing is down, its messages accumulate and it catches up later. If it's slow, lag grows and you scale consumers. Checkout answers right away.

Semantic coupling stays, though. A command asks a specific receiver to do something, so the order service still knows every consumer and what it should do. Analytics means a fourth command and another producer change. Queues also delete messages on consume, so analytics can't replay last month's orders when it arrives. Ordering guarantees are limited, and delivery is at-least-once, so each consumer must dedupe. Poison messages need a DLQ with an owner.

Contract ownership gets awkward. Each command belongs to its receiver, so the producer ends up writing to three contracts it doesn't own. For "an order was placed", that's a fact dressed up as three instructions.

## Option 3: an event on a log, published through an outbox

The order service accepts the order over REST with `202 Accepted`, writes the order and an outbox row in one local transaction, and a relay publishes `OrderPlaced` to the `orders.order-placed.v1` topic, keyed by order ID. Consumers read the topic at their own pace.

The local transaction is the piece that avoids the dual write (saving to the database and publishing to the broker without a shared transaction). Here it is, trimmed from `OrderService.java` in the repo:

```java
            insertOrder(orderId, customerId, totalCents);
            insertOutboxRow(orderId, "OrderPlaced", """
                    {"orderId":"%s","customerId":"%s","totalCents":%d}"""
                    .formatted(orderId, customerId, totalCents));
            connection.commit();
```

Both rows commit or neither does. If the relay crashes between publishing and marking the row as sent, it publishes again, so delivery is at-least-once and every consumer dedupes on the event ID.

The contract is a published AsyncAPI document. The payload part, trimmed from `order-events.asyncapi.yaml`:

```yaml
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

That description line is the ordering decision written into the contract: global order doesn't scale, so partition by the entity whose order matters.

![An automated sorting facility with roller conveyors carrying crates of items to their destinations](images/sorting-conveyor.jpg)

*Photo by [Diosming](https://unsplash.com/@diosming) on [Unsplash](https://unsplash.com/photos/automated-sorting-facility-with-conveyor-belts-NKhy_ekdTjg)*

Against the criteria, coupling is the loosest of the three. The order service states a fact and doesn't know who reacts, so analytics subscribes without a change to the producer, and it can replay history because the log keeps it. Failure modes look like the queue's: a down consumer catches up later, a slow one shows up as lag. Consistency is eventual, and the ADR says so plainly: the UI shows "processing" until fulfillment confirms. Contract ownership sits in one place. The order domain owns the topic, its schema and its compatibility mode (`BACKWARD`), and each consuming team owns its own DLQ and replay procedure.

The cost is operability. A partitioned log needs schema governance, consumer lag monitoring and retention planning, and the broker becomes tier-0 infrastructure. In the ADR's case the team already runs a managed Kafka cluster, which is a big part of why I'm comfortable with this option.

## The choice I'd make

For this interaction, I'd go with option 3, the same as the ADR. Several consumers now and more later point to publish/subscribe. Fulfillment can start seconds later, so there's no reason to couple checkout's availability to it. Analytics wants replay, and the business needs ordering per order, not globally. The outbox closes the dual-write gap, and the consumers' idempotency covers the duplicates the relay will produce.

I'd keep the queue for commands that have exactly one receiver, and keep REST out of the fan-out.

## Where it stops

This choice covers telling other domains that something happened, not everything around checkout.

- **The user waits for the answer:** a stock check or a stock reservation before the customer confirms is a synchronous query or command. The ADR itself says to revisit the decision if a consumer needs a synchronous answer before checkout completes.
- **Strong consistency is a business rule:** if the business can't accept lag between two steps, keep them inside one bounded context and one transaction instead of splitting them across an event.
- **The team can't operate a log:** if there's no managed broker and nobody to run one, a simpler design with clear timeouts and idempotency keys may be the better choice for now.
- **One consumer doing work:** a background job with per-message retries fits a queue better than a log. Kafka as a task queue for everything is its own anti-pattern.

Most checkouts mix these: REST at the edge with `202 Accepted`, a synchronous stock query where the customer waits, an event for everything that can happen later.

## Summary

All three options answer the same question about one interaction: who needs to know, how soon, and who owns the message. For an order that fans out to fulfillment, billing and notifications, an event published through an outbox gives the loosest coupling and a single contract owner, at the price of eventual consistency and a broker to run. Synchronous calls stay right where a person is waiting for the result.

How does your team decide between commands and events for a fan-out like this? Let me know your thoughts in the comments.

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights? Check out my GitHub, LinkedIn, and Speaker Deck. Happy coding!

Wallace Espindola, Solution Architect

- GitHub: <https://github.com/wallaceespindola/>
- LinkedIn: <https://www.linkedin.com/in/wallaceespindola/>
- Speaker Deck: <https://speakerdeck.com/wallacese>
- Email: <wallace.espindola@gmail.com>

**#softwarearchitecture #solutionarchitecture #eventdrivenarchitecture #microservices #kafka**

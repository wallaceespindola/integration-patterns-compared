# ADR-001: Publishing order placement to fulfillment, billing and notifications

## Context

An online store places about 2,000 orders an hour at peak (an example figure for this ADR, not a benchmark).
Three consumers react to a new order: fulfillment, billing and customer notifications. A fourth (analytics) is
planned. The customer must get an answer in under one second; fulfillment can start seconds later. Consumers are
owned by three different teams and deploy independently. The team already runs a managed Kafka cluster.

## Options considered

1. Synchronous REST calls from the order service to each consumer.
2. A message queue with one command per consumer.
3. An `OrderPlaced` integration event on a Kafka topic, published through a transactional outbox.

## Decision

Option 3. The order service accepts the order over REST (`202 Accepted`), writes the order and an outbox row in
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

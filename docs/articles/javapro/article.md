![Light trails twisting across a dark amber sky, with the words Patterns, not protocols](banner.png)

# Reliable integration in Java 25: outbox, idempotent consumers and backoff, with tests

**By Wallace Espindola, Solution Architect**<br>
[GitHub](https://github.com/wallaceespindola/) | [LinkedIn](https://www.linkedin.com/in/wallaceespindola/)

**TL;DR:** Reliable integration comes from a transactional outbox, an idempotent consumer and retries with capped, jittered backoff, plus signed webhooks at the edge, whichever broker carries the messages. This article walks through each one in plain Java 25 and JDBC, with the JUnit 5 test that pins it.

---

## Abstract

The integration failures I worry about most are a dual write that half succeeds, a redelivered message that ships an order twice, or retries that turn a slow dependency into an outage. This article walks through a small Java 25 module (plain JDBC on in-memory H2, JUnit 5, no framework) that implements the transactional outbox with a polling relay, the idempotent consumer, capped exponential backoff with full jitter and Standard Webhooks signature verification. For each one I state the design decision, show the code from the repository and name the test that fails if the decision is broken.

## The situation

Take an online store. When a customer places an order, the order service saves it and tells fulfillment, billing and notifications. The repository's sample decision record (`docs/adr/ADR-001-order-placed-events.md`) picks an `OrderPlaced` event on Kafka, published through a transactional outbox, keyed by order ID, with every consumer deduplicating on the event ID.

Swap Kafka for RabbitMQ and the failure modes stay: a crash between two writes, a duplicate delivery, a timeout downstream. That's why the repository's context file says "reliability comes from patterns, not protocols". This article covers the Java side of that claim. The code is in [integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared) under `examples/java-reliability`, and one command runs it:

```bash
make test
```

That runs `mvn -B verify`: 18 tests in five classes, no Docker, no broker. I ran it on Java 25 before writing this, and the build is green.

## The module at a glance

`Schema` creates four tables: `orders`, `outbox`, `processed_messages` and `shipments`. Every component gets a `java.sql.Connection` and a `java.time.Clock` through its constructor, and the broker client, the business side effect and the sleep between retries are single-method interfaces. So the tests need no mocking library: a lambda or `List::add` is enough.

![Component view of the java-reliability module: OrderService and OutboxRelay on the producer side, IdempotentConsumer with its handler on the consumer side, Retry and WebhookSignature at the edges, the four H2 tables and the test class that covers each component](diagrams/module-map.png)

I kept it framework-free on purpose. With `setAutoCommit(false)`, `commit()` and `rollback()` in the listing, the transaction boundary sits in the code you review, where a Spring proxy would hide it.

## Decision 1: no dual write

The dual write inserts the order, then publishes to the broker, with nothing tying the two together. A crash between them leaves an order nobody hears about, or an event for an order that was rolled back. The fix is to write the event as an `outbox` row in the same local transaction. Here's `OrderService`, trimmed from the repo (package and imports omitted):

```java
/** Writes the order and its OrderPlaced event in one local transaction: no dual write. */
public final class OrderService {

    /** Letters, digits and dashes only: the ID goes into the JSON payload without a JSON library. */
    private static final Pattern CUSTOMER_ID = Pattern.compile("[A-Za-z0-9-]{1,36}");

    private final Connection connection;
    private final Clock clock;

    public OrderService(Connection connection, Clock clock) {
        this.connection = connection;
        this.clock = clock;
    }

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

    private void insertOrder(String orderId, String customerId, long totalCents) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO orders (id, customer_id, total_cents) VALUES (?, ?, ?)")) {
            insert.setString(1, orderId);
            insert.setString(2, customerId);
            insert.setLong(3, totalCents);
            insert.executeUpdate();
        }
    }

    private void insertOutboxRow(String orderId, String eventType, String payload) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO outbox (id, aggregate_id, event_type, payload, created_at)
                VALUES (?, ?, ?, ?, ?)""")) {
            insert.setString(1, UUID.randomUUID().toString());
            insert.setString(2, orderId);
            insert.setString(3, eventType);
            insert.setString(4, payload);
            insert.setTimestamp(5, Timestamp.from(clock.instant()));
            insert.executeUpdate();
        }
    }
}
```

Both inserts run between `setAutoCommit(false)` and `commit()`, so the database makes them atomic without a distributed transaction. Any `SQLException` or `RuntimeException` rolls back and is rethrown. Catching both matters: if an unchecked exception skipped the rollback, restoring auto-commit in `finally` would commit the half-done transaction, because JDBC commits on that switch. The `finally` block restores the previous mode, which matters with a connection pool. The payload is built with `formatted`, so the guard at the top only lets letters, digits and dashes into `customerId`, which keeps quotes out of the JSON. A real service would use a JSON library.

The test that pins atomicity adds a `CHECK` constraint no outbox row can satisfy, then asserts that the order row is gone too:

```java
    @Test
    void failedTransactionLeavesNoOrphanEvent() throws Exception {
        try (Connection db = Db.fresh()) {
            try (Statement statement = db.createStatement()) {
                statement.execute("ALTER TABLE outbox ADD CONSTRAINT no_events CHECK (event_type = 'none')");
            }

            assertThrows(SQLException.class, () -> new OrderService(db, clock).placeOrder("customer-7", 4_990));
            assertEquals(0, Db.count(db, "SELECT COUNT(*) FROM orders"));
        }
    }
```

Commit after the first insert and this test fails. Its sibling `orderAndEventCommitTogether` checks the happy path.

## Decision 2: the relay is at-least-once

`OutboxRelay` polls unpublished rows in creation order and hands each to a `Publisher`, in production a Kafka producer send that waits for the ack. Trimmed from the repo (package and imports omitted):

```java
/**
 * Polls unpublished outbox rows in creation order and hands them to the broker.
 * A crash between publish and markPublished re-sends the row on the next run: delivery is at-least-once,
 * so consumers must be idempotent. In production, CDC (Debezium outbox router) can replace this poller.
 */
public final class OutboxRelay {

    /** The broker side, for example a Kafka producer send that waits for the ack. */
    @FunctionalInterface
    public interface Publisher {
        void publish(OutboxMessage message) throws Exception;
    }

    private final Connection connection;
    private final Publisher publisher;
    private final Clock clock;

    public OutboxRelay(Connection connection, Publisher publisher, Clock clock) {
        this.connection = connection;
        this.publisher = publisher;
        this.clock = clock;
    }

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

    private List<OutboxMessage> pending(int batchSize) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement("""
                SELECT id, aggregate_id, event_type, payload FROM outbox
                WHERE published_at IS NULL ORDER BY created_at, id LIMIT ?""")) {
            select.setInt(1, batchSize);
            try (ResultSet rows = select.executeQuery()) {
                List<OutboxMessage> messages = new ArrayList<>();
                while (rows.next()) {
                    messages.add(new OutboxMessage(rows.getString(1), rows.getString(2), rows.getString(3),
                            rows.getString(4)));
                }
                return messages;
            }
        }
    }

    private void markPublished(String id) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE outbox SET published_at = ? WHERE id = ?")) {
            update.setTimestamp(1, Timestamp.from(clock.instant()));
            update.setString(2, id);
            update.executeUpdate();
        }
    }
}
```

The relay publishes first and marks second, on purpose. If the relay crashes after the broker's ack but before `markPublished`, the next run sends the row again. The opposite order would lose the event on a crash, and a consumer can dedupe a duplicate but can't recover a message that never arrived. So delivery is at-least-once, and the consumer has to be idempotent.

![Activity diagram of one OutboxRelay.relay run: select pending rows in order, publish each, stop and return on the first publish failure, and a highlighted crash window between a successful publish and the published_at update](diagrams/relay-crash.png)

The `return published` inside the `catch` stops the run at the first failure instead of skipping ahead. If row 3 failed while row 4 went out, a consumer could see an order's cancellation before its placement. During a broker outage nothing gets through anyway, so stopping costs nothing.

`relayPublishesOnceThenMarksRows` shows that a second run returns zero after a successful one. This test shows that a failing broker leaves the row pending:

```java
    @Test
    void brokerFailureKeepsRowForNextRun() throws Exception {
        try (Connection db = Db.fresh()) {
            new OrderService(db, clock).placeOrder("customer-1", 1_000);
            OutboxRelay failing = new OutboxRelay(db, message -> {
                throw new IllegalStateException("broker down");
            }, clock);

            assertEquals(0, failing.relay(10));
            assertEquals(1, Db.count(db, "SELECT COUNT(*) FROM outbox WHERE published_at IS NULL"));
        }
    }
```

For production, the context file recommends change data capture instead of polling: the [Debezium Outbox Event Router](https://debezium.io/documentation/reference/stable/transformations/outbox-event-router.html) reads outbox inserts from the transaction log and routes them to Kafka topics. Its default columns are `id`, `aggregatetype`, `aggregateid`, `type` and `payload`, so design the table with the router in mind. `OrderService` stays the same.

![Colorful shipping containers stacked high in a container yard, many shipments moving through one controlled gate](images/shipping-containers.jpg)

*Photo by [frank mckenna](https://unsplash.com/@frankiefoto) on [Unsplash](https://unsplash.com/photos/assorted-color-filed-intermodal-containers-tjX_sniNzgQ)*

## Decision 3: dedupe in the same transaction as the side effect

"Check if we've seen this ID, then process" in two steps leaves a gap: two deliveries can both pass the check, and a crash between side effect and "seen" record brings the duplicate back. `IdempotentConsumer` inserts the message ID and runs the handler in one transaction, trimmed from the repo (package and imports omitted):

```java
/**
 * Records the message ID and applies the side effect in the same local transaction.
 * A redelivered message hits the primary key on processed_messages and is skipped.
 */
public final class IdempotentConsumer {

    /** The business side effect, run on the consumer's own connection and transaction. */
    @FunctionalInterface
    public interface Handler {
        void handle(Connection connection, OutboxMessage message) throws SQLException;
    }

    private final Connection connection;
    private final Handler handler;
    private final Clock clock;

    public IdempotentConsumer(Connection connection, Handler handler, Clock clock) {
        this.connection = connection;
        this.handler = handler;
        this.clock = clock;
    }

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
}
```

The primary key on `processed_messages.message_id` does the deduplication. A redelivery hits the constraint, `recordFirstDelivery` returns `false`, and the consumer rolls back. The `Handler` gets the consumer's own connection, so its writes (a row in `shipments` in the tests) commit or roll back with the ID. `duplicateDeliveryIsSkipped` consumes the same message twice and finds one shipment. The test I'd point to in a review is the failure case:

```java
    @Test
    void failedHandlerDoesNotMarkMessageProcessed() throws Exception {
        try (Connection db = Db.fresh()) {
            IdempotentConsumer failing = new IdempotentConsumer(db, (connection, message) -> {
                throw new SQLException("downstream constraint");
            }, Clock.systemUTC());

            assertThrows(SQLException.class, () -> failing.consume(ORDER_PLACED));
            assertEquals(0, Db.count(db, "SELECT COUNT(*) FROM processed_messages"));
        }
    }
```

Record the ID in its own transaction and this fails: a failed handler would leave the ID behind, and every redelivery would be skipped silently. The limit: this works when the side effect lives in the same database. For an external call you need an idempotency key (the repo's `orders.openapi.yaml` requires an `Idempotency-Key` header) or a naturally idempotent operation such as an upsert.

## Decision 4: retry idempotent calls at one layer, with full jitter

The context file names the anti-pattern: "retries at every layer multiplying load during an incident; retry at one layer with budgets". `Retry` takes the attempt limit, base, cap, a `RandomGenerator` and a `Sleeper` in its constructor. Its two methods, trimmed from the repo:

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

`delay` caps `base * 2^attempt` and returns a uniform random value up to it, the "full jitter" variant from the AWS Architecture Blog post [Exponential Backoff and Jitter](https://aws.amazon.com/blogs/architecture/exponential-backoff-and-jitter/), so clients that failed together don't retry in lockstep. `Math.min(attempt, 30)` keeps the shift from overflowing. The injected random and sleeper make the tests deterministic and instant: `givesUpAfterMaxAttempts` sees four calls and three sleeps, then the exception.

The class retries any `Exception`, which is why its Javadoc says "idempotent call". Retrying a `POST` without an idempotency key is how an order ships twice. In production I'd use Resilience4j (listed in the context file) and configure which exceptions count as retryable.

## Decision 5: verify webhook signatures first

The [Standard Webhooks specification](https://github.com/standard-webhooks/standard-webhooks/blob/main/spec/standard-webhooks.md) defines the `webhook-id`, `webhook-timestamp` and `webhook-signature` headers, signs `msg_id.timestamp.payload` with HMAC-SHA256, sends `v1,` plus Base64 and prefixes secrets with `whsec_`. `WebhookSignature.sign` builds exactly that string. The check, trimmed from the repo:

```java
    /** True only if the timestamp is fresh and one of the space-separated signatures matches. */
    public boolean verify(String id, String timestampHeader, String body, String signatureHeader) {
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader);
        } catch (NumberFormatException e) {
            return false;
        }
        Duration age = Duration.between(Instant.ofEpochSecond(timestamp), clock.instant()).abs();
        if (age.compareTo(TOLERANCE) > 0) {
            return false;
        }
        byte[] expected = sign(id, timestamp, body).getBytes(StandardCharsets.UTF_8);
        for (String candidate : signatureHeader.split(" ")) {
            if (MessageDigest.isEqual(expected, candidate.getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        return false;
    }
```

The header is a space-separated list, so during key rotation the provider sends both signatures and either one passes. `MessageDigest.isEqual` is the constant-time comparison the spec asks for, so response timing leaks nothing. The timestamp check blocks replays. The spec asks for "some allowable tolerance" without a value, and this module uses five minutes. A malformed timestamp returns `false` instead of throwing. The tests use a fixed `Clock`, so `rejectsAReplayOutsideTheTolerance` can sign a message ten minutes in the past and see it rejected. After verifying, enqueue the event, return a 2xx fast and process it through an idempotent consumer, because the provider retries with the same `webhook-id`.

## Design claims and the tests that pin them

This is the table I'd put in the pull request. Each claim maps to a test in `src/test/java/io/github/wallaceespindola/integration/`:

| Design claim | Test |
| --- | --- |
| Order and event commit together | `OutboxTest.orderAndEventCommitTogether` |
| A failed transaction leaves no orphan | `OutboxTest.failedTransactionLeavesNoOrphanEvent` |
| Each row is published once, then marked | `OutboxTest.relayPublishesOnceThenMarksRows` |
| A broker failure keeps the row pending | `OutboxTest.brokerFailureKeepsRowForNextRun` |
| The relay stops at the first failure to keep order | `OutboxTest.relayStopsAtFirstFailureToKeepOrder` |
| A re-sent event is applied once | `OutboxToConsumerTest.reSentEventIsAppliedOnce` |
| A duplicate has no second side effect | `IdempotentConsumerTest.duplicateDeliveryIsSkipped` |
| A failed handler leaves no dedupe record | `IdempotentConsumerTest.failedHandlerDoesNotMarkMessageProcessed` |
| Backoff stays under the capped ceiling | `RetryTest.delayStaysUnderTheCappedExponentialCeiling` |
| Transient failures retry, persistent ones surface | `RetryTest.succeedsAfterTransientFailures`, `givesUpAfterMaxAttempts` |
| Valid and rotated signatures pass | `WebhookSignatureTest.acceptsAValidSignature`, `acceptsWhenOneOfSeveralSignaturesMatches` |
| Tampered, replayed and malformed requests fail | `rejectsATamperedBody`, `rejectsAReplayOutsideTheTolerance`, `rejectsAMalformedTimestamp` |

The last two rows cover the relay's sharpest edges. A publisher that rejects the second of three rows proves the relay stops there, and the end-to-end test simulates a crash before `markPublished`: the broker sees the event twice and the shipping table gets one row.

## Where this stops

- **Concurrent relays:** two instances would publish the same rows. Run one, claim rows with `SELECT ... FOR UPDATE SKIP LOCKED` where the database supports it, or use CDC.
- **Table growth:** prune published outbox rows and dedupe IDs older than the broker's redelivery window.
- **Poison messages:** route them to a DLQ with an owner and a replay procedure, as ADR-001 requires.
- **Observability:** watch the age of the oldest pending outbox row, the duplicate rate and DLQ depth.

## Conclusion

None of these classes depends on a broker or a protocol. The outbox makes order and event atomic. The relay trades duplicates for never losing an event and keeps order. The consumer lets a primary key turn duplicates into no-ops, in the side effect's transaction. Retry spreads load with full jitter at one layer, and the webhook check compares in constant time and rejects stale timestamps. Each claim has a test you can break on purpose.

Clone the repo, run `make test`, then delete the `connection.rollback()` in the `catch` block of `IdempotentConsumer.consume` and see which test fails. Which of these patterns does your team still leave to the broker? Let me know in the comments.

## References

- integration-patterns-compared, [GitHub](https://github.com/wallaceespindola/integration-patterns-compared)
- Transactional outbox pattern, [microservices.io](https://microservices.io/patterns/data/transactional-outbox.html)
- Debezium: Outbox Event Router, [debezium.io](https://debezium.io/documentation/reference/stable/transformations/outbox-event-router.html)
- Standard Webhooks specification, [GitHub](https://github.com/standard-webhooks/standard-webhooks/blob/main/spec/standard-webhooks.md)
- Exponential Backoff and Jitter, [AWS Architecture Blog](https://aws.amazon.com/blogs/architecture/exponential-backoff-and-jitter/)
- Resilience4j, [resilience4j.readme.io](https://resilience4j.readme.io/)

---

## Author bio

Wallace Espindola is a software engineer and solution architect working with Java/Spring Boot, Python/FastAPI and cloud-native microservices on Kubernetes and OpenShift. He designs integration architectures across REST, gRPC, messaging and event streaming, and documents the decisions in ADRs and runnable examples.

Reach him on [LinkedIn](https://www.linkedin.com/in/wallaceespindola/) or [GitHub](https://github.com/wallaceespindola/).

---

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

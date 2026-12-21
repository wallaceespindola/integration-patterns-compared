---
title: "What I learned building a webhook receiver that survives retries"
platform: Hashnode
author: Wallace Espindola
subtitle: "A build log: the naive receiver, the four ways it breaks under provider retries and the receive, verify, enqueue, dedupe design that held"
description: "Build log of a Java 25 webhook receiver: Standard Webhooks signatures, replay window, key rotation, fast acks and a dedupe table, with tests."
tags: [java, webhooks, security, distributed-systems, testing]
---

![Dark blue and violet banner with glowing light ribbons crossing at a bright point, with the words Ack fast](banner.png)

# What I learned building a webhook receiver that survives retries

Wallace Espindola, Solution Architect · [GitHub](https://github.com/wallaceespindola/) · [LinkedIn](https://www.linkedin.com/in/wallaceespindola/)

**TL;DR:** A webhook receiver that does its work inside the request breaks as soon as the provider retries. What held up was a small split: verify the signature and timestamp, enqueue the raw event, answer 2xx fast, then process it in a worker that dedupes on `webhook-id`.

The goal I set myself was small. A logistics provider sends `shipment.delivered` events to an e-commerce backend, and the backend has to react once per event: mark the order delivered, kick off whatever comes next. The provider signs its requests in the [Standard Webhooks](https://www.standardwebhooks.com/) format and retries when the receiver doesn't answer in time. I wanted a receiver I could trust under those retries, with tests that prove each property instead of hoping for it.

The code lives in the `examples/java-reliability` module of [integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared): Java 25, plain JDBC on in-memory H2 and JUnit 5, so `make test` runs without Docker or a broker. This log walks through the first version I sketched, each place it breaks, the code and test that fix it, and what the design still doesn't handle. It isn't a guide to a specific webhook vendor or to running a queue in production.

## The first sketch

The naive receiver is what most of us write the first time. One HTTP endpoint reads the body, computes the expected signature, compares it to the header with `String.equals`, parses the JSON, updates the order and returns 200. (That sketch never made it into the repo, so I'll describe it rather than show it as repo code.)

It works in a demo. Every request arrives once, the handler is fast and the secret never changes. Then I read the [Standard Webhooks specification](https://github.com/standard-webhooks/standard-webhooks/blob/main/spec/standard-webhooks.md) against it, line by line, and each line I checked removed one of those assumptions. Four dead ends came out of that reading.

## Dead end 1: doing the work inside the request

The provider holds the connection open while my handler runs. The spec recommends a request timeout "somewhere between 15 and 30s", and a delivery only counts as successful when it gets a `2xx` response. If updating the order calls another service, waits on a lock or hits a slow database, the provider gives up, marks the attempt failed and tries again later.

That retry is the provider doing its job. The trouble is that my handler may well have finished the work after the provider stopped waiting. Now the same event arrives a second time, and the receiver processes it again. So a slow handler produces duplicates on top of the timeouts.

The spec is clear about the identity of those repeats: `webhook-id` "remains the same no matter how many times a webhook that has failed is retried". That's the key I'll dedupe on later. The structural fix comes first, though, because the HTTP handler must not be where the business work happens. It should check the request is genuine, hand the event off and answer.

There's no test in the repo for this dead end, because the repo has no HTTP layer. It's a design property, and the diagram further down is where it lives.

## Dead end 2: comparing signatures with equals

Standard Webhooks signs the string `msg_id.timestamp.payload` with HMAC-SHA256 and sends the result in the `webhook-signature` header as a version prefix, a comma and the Base64 signature (`v1,...`). The secret arrives Base64 encoded with a `whsec_` prefix. Here is the signing half, trimmed from `WebhookSignature.java` in the repo:

```java
    public String sign(String id, long timestampSeconds, String body) {
        String content = id + "." + timestampSeconds + "." + body;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] digest = mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
            return "v1," + Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }
```

The id and timestamp go into the signed content along with the body, and dead end 3 relies on that.

My sketch compared the computed value with `String.equals`. The spec tells you to "use a constant time comparison function" and warns that skipping it opens the door to timing attacks: a comparison that stops at the first mismatching byte leaks, through response time, how much of a guessed signature was right. The JDK already has the right tool. The [`MessageDigest.isEqual` Javadoc](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/security/MessageDigest.html) says that for a non-empty second argument "the calculation time depends only on the length of `digesta`", not on the contents of either array.

The tests pin the behavior I can check in a unit test. Here are the fixed clock, secret and body they share, trimmed from `WebhookSignatureTest.java`:

```java
    private static final long NOW = 1_766_275_200L;
    private static final String SECRET =
            "whsec_" + Base64.getEncoder().encodeToString("test-secret-of-32-bytes-length!!".getBytes());
    private static final String BODY = "{\"type\":\"shipment.delivered\",\"orderId\":\"order-42\"}";

    private final WebhookSignature signature =
            new WebhookSignature(SECRET, Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));
```

And the two tests that say a good signature passes and a changed body fails:

```java
    @Test
    void acceptsAValidSignature() {
        String header = signature.sign("msg_1", NOW, BODY);

        assertTrue(signature.verify("msg_1", String.valueOf(NOW), BODY, header));
    }
```

```java
    @Test
    void rejectsATamperedBody() {
        String header = signature.sign("msg_1", NOW, BODY);

        assertFalse(signature.verify("msg_1", String.valueOf(NOW), BODY.replace("42", "43"), header));
    }
```

No unit test proves constant-time behavior, though. Timing tests are noisy and flaky, so the pin here is the call to `MessageDigest.isEqual` itself, which shows up in code review if someone swaps it out.

## Dead end 3: a valid request, sent again

A correct signature proves the provider sent those bytes. It doesn't prove the provider sent them just now. Anyone who captured one signed request could post it again later, and the HMAC would still match.

That's why the timestamp sits inside the signed content. The spec asks receivers to check that `webhook-timestamp` is "within some allowable tolerance of the current timestamp to prevent replay attacks", without fixing a number. I picked five minutes. It's also why retries don't trip the check: the spec says "every time an attempt is retried the timestamp of the attempt is updated", so each retry carries a fresh timestamp and a fresh signature.

Here is the verification method, trimmed from `WebhookSignature.java`:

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

Three choices in there. The timestamp is parsed before anything else, and garbage returns `false` instead of throwing a 500 that would invite yet another retry. The age uses `abs()`, so a timestamp far in the future is as suspicious as one far in the past. And the class takes a `Clock`, which is what makes the next two tests deterministic:

```java
    @Test
    void rejectsAReplayOutsideTheTolerance() {
        long tenMinutesAgo = NOW - 600;
        String header = signature.sign("msg_1", tenMinutesAgo, BODY);

        assertFalse(signature.verify("msg_1", String.valueOf(tenMinutesAgo), BODY, header));
    }
```

```java
    @Test
    void rejectsAMalformedTimestamp() {
        assertFalse(signature.verify("msg_1", "yesterday", BODY, "v1,anything"));
    }
```

The window doesn't close the gap completely. A request replayed within those five minutes still verifies. Dedupe on `webhook-id` covers that case, which is one more reason the worker below needs it.

## Dead end 4: key rotation and several signatures

My sketch assumed one signature per header. The spec defines the header as "a space delimited list of signatures", and the reason is rotation: for a while the provider signs with both the old and the new secret, so receivers can switch keys with zero downtime. A receiver that compares the whole header against one expected value fails every request during that window, which looks exactly like a provider outage from the outside.

The loop over `signatureHeader.split(" ")` in `verify` handles it: any candidate that matches is enough. The test sends a stale signature first and the real one second:

```java
    @Test
    void acceptsWhenOneOfSeveralSignaturesMatches() {
        String header = "v1,c3RhbGUtc2lnbmF0dXJl " + signature.sign("msg_1", NOW, BODY);

        assertTrue(signature.verify("msg_1", String.valueOf(NOW), BODY, header));
    }
```

Comparing the full `v1,...` string, prefix included, also means a candidate with a different version prefix never matches. The spec reserves other prefixes for asymmetric signatures, and this class only handles `v1`.

![Dozens of old mailboxes of different colors fixed to a fence, each waiting for its own deliveries](images/old-mailboxes.jpg)

*Photo by [Michael Kora](https://unsplash.com/@mikekora) on [Unsplash](https://unsplash.com/photos/a-collection-of-various-old-mailboxes-OsGNQgXNikM)*

## The fix: receive, verify, enqueue, ack fast

With the four dead ends mapped, the receiver shrinks to almost nothing. It reads the three headers (`webhook-id`, `webhook-timestamp`, `webhook-signature`), runs `verify` on the raw body, and then does one of two things. An invalid or stale request gets a 401. A valid one goes onto an internal queue as the raw event, and the provider gets a 2xx within seconds. The repo's context notes list this as the receive-then-enqueue pattern: ack fast, process asynchronously.

![Sequence diagram: the provider posts an event with webhook-id, webhook-timestamp and webhook-signature headers; the endpoint verifies the HMAC and timestamp, answers 401 if invalid or stale, otherwise enqueues the raw event and returns 2xx within seconds; a worker takes the event from the internal queue, inserts the webhook-id into a dedupe table and skips the event if already seen or applies the side effect the first time; a note says the provider retries on timeout or 5xx with the same webhook-id every retry](diagrams/webhook-receiver.png)

Verify against the raw bytes you received, before any JSON parsing or reformatting, because the HMAC covers the exact payload. And enqueue the raw event, not a mapped domain object, so a mapping bug in the worker can be fixed and replayed without asking the provider for anything.

The endpoint now has no reason to be slow. It doesn't touch the order, call other services or wait on locks. That makes dead end 1 go away, mostly. Duplicates still arrive (a network blip after my 2xx left the building is enough), but they no longer pile up because of my own latency.

## Dedupe in the worker

The worker is where the business work happens, and where the duplicates have to stop. The spec's own advice is to "use the `webhook-id` header as an idempotency key". The repo's `IdempotentConsumer` does that with a table and a transaction. Here is its `consume` method, trimmed from `IdempotentConsumer.java`:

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

And the insert that does the deduping, trimmed from the same file:

```java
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

The primary key on `processed_messages.message_id` is what dedupes. I didn't write a "check, then insert" lookup, because two workers can both check, both see nothing and both proceed. An insert against a unique key has exactly one winner, and the database decides it.

The other half is that the insert and the side effect share one local transaction. If the handler fails, the rollback removes the dedupe row too, so the next delivery gets a real second chance instead of being skipped as "already processed". The two tests pin both halves:

```java
    @Test
    void duplicateDeliveryIsSkipped() throws Exception {
        try (Connection db = Db.fresh()) {
            IdempotentConsumer consumer =
                    new IdempotentConsumer(db, IdempotentConsumerTest::createShipment, Clock.systemUTC());

            assertTrue(consumer.consume(ORDER_PLACED));
            assertFalse(consumer.consume(ORDER_PLACED));
            assertEquals(1, Db.count(db, "SELECT COUNT(*) FROM shipments"));
        }
    }
```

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

The consumer takes the repo's `OutboxMessage` record, because the same class also serves the outbox example. For webhooks the worker puts `webhook-id` in the record's `id` field and the raw body in `payload`. The pattern doesn't care where the ID came from, only that it stays the same across redeliveries, which Standard Webhooks guarantees.

The transaction boundary has a limit too. It only covers side effects in the same database. If the handler calls an external API, that call isn't rolled back with the row, so it needs its own idempotency key on the far side.

## What still isn't covered

The design handles retries, duplicates, tampering, replays and key rotation. These are still open:

- **Out-of-order events:** the spec doesn't address ordering, and webhooks can arrive out of order. A `shipment.delivered` retry can land after a newer status. Dedupe doesn't help here. You need a version or timestamp on the business entity and a rule that ignores stale updates.
- **Receiver down longer than the retry window:** the spec suggests a retry schedule "spanning multiple days" with exponential backoff and jitter. If your endpoint stays down beyond the provider's window, those events are gone from the push channel. You need a reconciliation path, usually a list or fetch API on the provider side, to catch up.
- **A growing dedupe table:** `processed_messages` grows forever in the example. In production it needs a retention job, and the retention has to outlast the provider's retry schedule or old duplicates slip through.
- **Registration and exposure:** the endpoint must be publicly reachable, and the registration side has its own risk (avoid SSRF when users can register URLs). Neither is in the repo.
- **The HTTP layer itself:** the repo verifies and dedupes, but it has no endpoint class or queue. Those are framework choices, and the diagram is the contract they have to meet.

## Wrapping up

Each dead end came from an assumption in the first sketch: that one request means one event, that string equality is fine for secrets, that a valid signature means a fresh request and that there's only one key. Dropping those assumptions gave a receiver that verifies with `MessageDigest.isEqual` inside a five-minute window, accepts any of several signatures, answers fast and leaves the real work to a worker that dedupes on `webhook-id` in the same transaction as the side effect. Run `make test` in the repo and every property above has a test behind it except the timing one.

Which part bit you first when you put a webhook receiver in front of real retries? I'd like to hear in the comments.

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

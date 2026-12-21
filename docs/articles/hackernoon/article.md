---
title: "Your microservices are a distributed monolith with extra hops"
platform: HackerNoon
author: Wallace Espindola
description: "Services that call each other synchronously keep the monolith's coupling and add network failures. Fewer hops, an outbox and one retry layer fix it."
tldr: "Splitting a monolith into services that call each other synchronously keeps the old coupling and adds the network: availability multiplies down, slow callees pile up threads and stacked retries become storms. Cut sync hops, add an outbox-backed async boundary and retry at one layer."
tags: [microservices, software-architecture, distributed-systems, system-design, event-driven-architecture, resilience, java, backend-development]
category: Software Engineering
original: yes
---

![Dark violet background with a glowing pink and lilac ribbon of light twisting into a knot, and the words Extra hops on the left](banner.png)

# Your microservices are a distributed monolith with extra hops

Wallace Espindola, Solution Architect · [GitHub](https://github.com/wallaceespindola/) · [LinkedIn](https://www.linkedin.com/in/wallaceespindola/)

**TL;DR:** Splitting a monolith into services that call each other synchronously keeps the old coupling and adds the network: availability multiplies down, slow callees pile up threads and stacked retries become storms. Cut sync hops, add an outbox-backed async boundary and retry at one layer.

Picture a checkout request in an online store. It's a made-up composite, but you'll recognize the shape. The checkout service calls cart, cart calls pricing, pricing calls inventory, inventory calls shipping quotes, and somewhere at the end a notification service sends the "thanks for your order" email. Five services, five repos, five pipelines, five on-call rotations. The architecture diagram looks great on a slide.

Now picture the shipping quote service getting slow on a busy evening. It still answers, only much later than usual.

Inventory's threads wait on shipping. Pricing's threads wait on inventory. Cart waits on pricing. Every hop has its own retry policy, written by a different team in a different sprint, so every hop also starts calling again. The customer sees a spinner, then an error, then clicks "Place order" a second time. That second click starts the whole thing over.

My opinion after that scene: a set of services wired together with synchronous calls is a monolith whose function calls became network calls. You kept the coupling and added latency, partial failure and a bigger cloud bill.

Everything below is backed by the decision framework and the tested Java examples in the [integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared) repo. I don't have benchmarks or incident reports to offer here, so the argument rests on the arithmetic and the code.

## The math your architecture diagram doesn't show

Availability multiplies across a synchronous chain. If a request depends on five services at 99.9% each, the chain's ceiling is about 99.5% (0.999 to the power of five). That's before you count the gateway, the database or DNS having a bad day.

The monolith had one deployable to keep alive. The "microservices" version needs all five up at the same moment for a single checkout to work. The repo's context file calls this out by name in its anti-pattern list: a **distributed monolith** is "long synchronous call chains where every service must be up for anything to work."

The diagram puts the chain on top and an async boundary underneath:

![Two flowcharts. Top: a client calls services A through E in a synchronous chain, each at 99.9 percent, with a note that the ceiling is about 99.5 percent. Bottom: the client calls only service A, which hands off to a broker, and services B, C and D consume later](diagrams/sync-vs-async.png)

In the bottom half the client only depends on service A. The broker holds the work, and B, C and D catch up whenever they're ready. The multiplication stops at the boundary.

## Slow is worse than down

A dead service at least fails fast (if you set timeouts, which is its own article). A slow one is sneakier. The failure-mode table in the repo puts it plainly for synchronous calls: when the callee is slow, "threads and connections pile up; timeouts needed." For the asynchronous side the same failure reads "lag grows; autoscale consumers, watch retention."

One of those is a page at 3 a.m. The other is a dashboard someone looks at after breakfast.

The thread pile-up is what turns one slow service into a slow everything. Each waiting caller holds a thread and a connection. Its own callers then wait on it. The slowness travels upstream, hop by hop, until the edge is out of capacity and healthy services start failing too, because they share a pool with the sick path.

## Retries at every layer: the storm you configured yourself

Nobody did anything wrong locally here. Every team added a retry. Retrying a flaky call is reasonable advice, so each hop got one.

Stack them and the numbers multiply again. If the gateway, service A and service B each try a call up to three times, one click can reach the slow service at the bottom up to 3 x 3 x 3 = 27 times. And all of that lands while it's already struggling. The repo lists this as **retry storms**: "retries at every layer multiplying load during an incident; retry at one layer with budgets."

![Two flowcharts. Top: one click passes a gateway, service A and service B that each retry three times, so the slow service C receives up to 27 calls. Bottom: only service A retries three times with jitter, the gateway and service B do not retry, so service C receives up to 3 calls](diagrams/retry-storm.png)

The fix in the diagram is boring on purpose. Pick one layer that owns the retry, give it a budget, and let everything else fail fast and return the error.

![Dozens of labelled blue network cables plugged into switches in a dark server rack](images/tangled-network-cables.jpg)

*Photo by [Scott Rodgerson](https://unsplash.com/@scottrodgerson) on [Unsplash](https://unsplash.com/photos/a-bunch-of-blue-wires-connected-to-each-other-PSpf_XgOM5w)*

## The contrarian bit: splitting made it worse

The usual pitch is that microservices give you independent deploys, independent scaling and fault isolation. Fair enough, when the boundaries are real. But a service that can't answer a request until three other services answer first is a remote procedure in someone else's process.

So my take: if your split didn't introduce any asynchronous boundaries, you probably made things worse than the monolith you started from. The monolith's in-process calls didn't time out, didn't retry, didn't need mTLS and didn't fail halfway. Your new version does all of that, and the coupling is exactly where it was. It's just harder to see now, because it lives in network calls instead of import statements.

I'm not arguing for going back to the monolith. The split just isn't finished until the coupling breaks somewhere.

## What I'd do instead

Three moves, in this order.

### Fewer synchronous hops

Ask the first question from the repo's framework for every call: does the caller need the answer to continue? If yes, keep it synchronous, and keep the chain to one or two hops with timeouts and caching. If no, it doesn't belong in the request path at all.

In the checkout scene, the customer needs to know the order was accepted. They don't need the email sent, the shipment booked or the analytics updated before the page loads. A common hybrid fits here: accept the request synchronously with `202 Accepted`, do the rest asynchronously and let the UI show "processing" until it's done.

### An async boundary that doesn't lie

The tempting shortcut is to save the order and then publish an event to the broker. Two writes, no transaction between them. If the process dies in between, you either lose the event or publish one for an order that never committed. That's the dual-write problem, and it's on the anti-pattern list too.

The transactional outbox fixes it by writing the event as a row in the same local transaction as the order. Here's the `placeOrder` method, trimmed from the repo's `OrderService.java`:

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

Both inserts commit together or roll back together. A relay (or CDC with Debezium in production) then publishes the outbox rows to the broker. A crash between publish and mark means the row goes out again, so delivery is at-least-once and consumers have to be idempotent. The repo has an `IdempotentConsumer` for exactly that.

### Retry at one layer, with jitter

Pick the layer that owns retries, usually the one closest to the decision about whether the operation is safe to repeat. Retry only idempotent calls. Here's the delay calculation, trimmed from the repo's `Retry.java`:

```java
    /** Full jitter: a random delay between zero and min(cap, base * 2^attempt). */
    public Duration delay(int attempt) {
        long ceiling = Math.min(cap.toMillis(), base.toMillis() << Math.min(attempt, 30));
        return Duration.ofMillis(random.nextLong(ceiling + 1));
    }
```

The ceiling grows exponentially up to a cap, and the actual wait is a random value between zero and that ceiling. The randomness matters: without it, every client that failed at the same moment retries at the same moment, and you've rebuilt the storm with better manners. The class javadoc says the rest: "Retry at one layer only: retries stacked at every hop multiply load during an incident."

## Where this take doesn't fit

I'd be overselling it if I said "make everything async." Some calls should stay synchronous, and a few cases flip the whole argument:

| Situation | What I'd keep | Why |
| --- | --- | --- |
| A query the user is waiting for | A synchronous call, one or two hops, timeouts, caching | There's nothing to do later: the answer is the point |
| Calls inside one bounded context | Direct calls, in-process where possible | Same team, same data, strong consistency is cheap here |
| The business can't accept lag | A sync call or one database transaction | Sagas and events add eventual consistency by design |
| Nobody can run a broker at 3 a.m. | A simpler synchronous design | A broker you can't operate is worse than the chain |

The async side isn't free either. You get eventual consistency, duplicates to dedupe, ordering per key to think about and a DLQ that needs an owner. If your "five services" really belong to one bounded context and one team, the simpler fix might be merging some of them back, which puts the boundary where the coupling already is.

## Wrapping up

A pile of services that call each other synchronously is still a monolith, only now it fails over the network. Availability multiplies down the chain, slow callees drag their callers with them, and retries at every hop turn a bad minute into an outage. The way out is fewer synchronous hops, an outbox-backed async boundary where the caller doesn't need the answer, and retries owned by exactly one layer.

If you traced your busiest user request end to end today, how many synchronous hops would you count before the first one that could have been an event?

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

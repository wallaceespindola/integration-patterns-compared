---
title: "Write down the failure mode before you pick the protocol"
platform: Substack
newsletter: Code & Coffee
author: Wallace Espindola
description: "Before anyone names REST, Kafka or MQTT, list what happens when the other side is down, slow, duplicated or out of order, and who can fix it at 3am. A small habit for integration design."
tags: [software-architecture, integration-patterns, event-driven-architecture, reliability]
---

**Suggested subject line:** Name the failure before you name the protocol

*Preview text: Seven failure modes and one 3am question to answer before anyone says Kafka.*

---

![Abstract sunset-coloured ribbon of light trails crossing a dark purple sky, with the words Failure first](banner.png)

# Write down the failure mode before you pick the protocol

Wallace Espindola, Solution Architect<br>
GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/>

**TL;DR:** Before you name a protocol for a new integration, write down what happens when the other side is down, slow, duplicated, out of order, fed a bad message, hit by a schema change or half finished, and what your team can actually run at 3am. Put that list in the ADR.

Hey folks,

Some design review habits first. A new integration shows up on the board: devices need to send readings somewhere, or an order needs to reach three other teams. Within a couple of minutes someone says "Kafka", someone else says "just a REST call", and the rest of the meeting is about the tool. The question of what breaks, and who gets paged when it does, comes up weeks later in production.

I've been writing up a guide to choosing integration styles in a public repo, [integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared). The core message there is that there is no best protocol, only the best fit for a given interaction. This issue is the coffee-length version of one habit from it: list the failure modes before you pick the protocol, and write them down where the decision lives.

## The habit: seven failures and one question

The guide has a short table of failure modes (section 1.8 of `docs/context.md`). Every integration meets all of them sooner or later. Before anyone writes a protocol name on the whiteboard, I'd go through them as plain questions:

1. **Callee down:** the other side is offline. Do we fail, degrade or wait?
2. **Callee slow:** it answers, but late. What piles up on our side?
3. **Duplicate delivery:** the same request or message arrives twice. Does anything happen twice?
4. **Out-of-order delivery:** the second update lands before the first. Who notices?
5. **Poison message:** one bad input that can never succeed. Does it block everything behind it?
6. **Schema change:** the producer adds or renames a field. When do consumers find out?
7. **Partial failure:** step two of a flow worked and step three didn't. Who undoes step two?

Then one more question, which the guide lists with the other drivers in section 1.1: what can the team operate at 3am? Its answer is blunt, and I agree with it: a broker you cannot run is worse than a simpler synchronous design.

What I like about this list is that the answers already point at a style. The same table shows that a synchronous call and an asynchronous one fail in very different ways. When the callee is down, a REST or gRPC caller fails or degrades, with a risk of cascade, while a queue or log just accumulates messages and the consumers catch up later. Duplicates are a bug to prevent on a synchronous path (retries without idempotency keys double-apply) and the normal case on an asynchronous one (consumers must dedupe). A poison message gets a 4xx back to the caller in one world, and blocks a partition or loops in the other unless you route it to a dead-letter queue (DLQ).

So the failure list does most of the work of the protocol choice. The decision flow in the repo gets you to a candidate quickly, and the list tells you whether you can live with it:

![Decision flow for choosing an integration style: if the caller needs the answer, pick by consumer (REST with OpenAPI for partners, gRPC internally, GraphQL via a BFF for many screens, MCP for AI agents); if not, pick by push target (SSE or WebSockets for browsers, signed webhooks for other companies), then by consumers (a queue for one command, event streaming for many facts), then CDC with outbox for row changes or batch for large latency-tolerant data](diagrams/decision-flow.png)

## What it looks like on a telemetry platform

Here's the kind of system where the habit earns its keep. The guide's IoT reference architecture (section 1.10) looks like this: devices publish over MQTT 5 to a regional broker, a bridge forwards telemetry to Kafka, stream processing detects anomalies, alerts go out through webhooks and push notifications, commands go back to devices over MQTT with QoS 1, and dashboards subscribe over WebSockets.

That's six styles in one platform, which is normal (most real systems combine several), and each boundary fails in its own way. Here's roughly how I'd fill it in for the telemetry path, before writing the ADR:

| Failure | What happens here | What we write down |
| --- | --- | --- |
| Callee down | The backend is offline; the broker and Kafka hold the readings | Retention long enough to cover the longest outage we plan for |
| Callee slow | Consumer lag grows behind the bridge | Lag is a first-class metric; autoscale consumers, watch retention |
| Duplicate | QoS 1 means at least once, so a reading or a command can arrive twice | Consumers dedupe; device commands are safe to apply twice |
| Out of order | Readings from many devices interleave across partitions | Partition by device ID; no ordering promised across devices |
| Poison message | One malformed payload from a buggy firmware build | Route to a DLQ with an owner and a replay procedure |
| Schema change | MQTT doesn't define a payload format | Agree on a convention (Sparkplug B, for example) and a compatibility rule |
| Partial failure | Anomaly detected, alert webhook fails | Retry with backoff and jitter, only because the alert is idempotent |

None of these rows is exotic. The QoS row is the easiest one to skip: MQTT's QoS 1 is at-least-once delivery, so a command sent back to a device can show up twice, and "turn the valve 10 degrees" applied twice is a different outcome than "set the valve to 40 degrees". Writing the row down is what makes someone ask which kind of command you're sending.

The 3am row deserves its own line in the notes. The guide is plain about it: self-hosting Kafka, RabbitMQ or an MQTT broker is a product in itself (upgrades, capacity, security, DR), and the default is a managed offering unless cost at scale, data residency or latency justifies running it yourself. If nobody on the team has run a broker in production, that's a failure mode too, and it belongs in the list.

![A cup of coffee between an open book, printed notes and a laptop on a wooden desk](images/coffee-laptop-notebook.jpg)

*Photo by [Vladyslav Bahara](https://unsplash.com/@vladbahara) on [Unsplash](https://unsplash.com/photos/cup-of-coffee-in-between-of-open-book-and-black-laptop-EOva41PiBYg)*

## Where the list ends up: the ADR's Consequences

A failure list that stays on a whiteboard photo doesn't help the next person. The guide's ADR template (section 1.12) has a Consequences section that asks for exactly this: coupling introduced, failure modes, operational cost, security model, migration path and what would make us revisit.

The repo has one filled-in example, for an online store that publishes an `OrderPlaced` event to fulfillment, billing and notifications through a transactional outbox. Here's its Consequences section, trimmed from the repo (`docs/adr/ADR-001-order-placed-events.md`):

```markdown
## Consequences

- Consumers see the order seconds later, not instantly. The UI shows "processing" until fulfillment confirms.
- Delivery is at-least-once. Every consumer dedupes on the event ID (idempotent consumer).
- The order domain owns the topic, its schema and its compatibility mode (`BACKWARD`).
- Failed messages go to a per-consumer DLQ owned by the consuming team, with a documented replay procedure.
- Revisit if a consumer needs a synchronous answer before checkout completes (for example, stock reservation).
```

Read it against the seven questions. The first bullet is the "callee slow" answer made visible to users. The second is duplicate delivery, with the fix named. The third is schema change, with an owner and a compatibility mode. The fourth is the poison message, with a DLQ that belongs to a team and a replay procedure. Out-of-order delivery is handled in the Decision section, where the event is keyed by order ID. The last bullet says when the whole thing stops being the right answer.

The repo also has the code behind two of those bullets, in `examples/java-reliability`: an `IdempotentConsumer` that writes the dedupe row and the side effect in one transaction, and an `OutboxRelay` whose tests show that a crash between publish and mark re-sends, which is exactly why the consumer has to dedupe. `make test` runs them without Docker or a broker.

A short table in the Consequences works too, if your team prefers it to bullets. The format matters less than the habit of filling it in before the protocol is fixed.

## Where it doesn't pay off

I wouldn't run this for every call in the codebase. A few cases where it's mostly ceremony:

- **Calls inside one bounded context:** the guide's default there is a direct call, in-process where possible. The failure list collapses to "the process is down", and you already know what that means.
- **Throwaway prototypes:** if the integration will be deleted in two weeks, write one line ("no retries, no DLQ, prototype only") and move on.
- **Decisions already made by someone else:** a partner that mandates SOAP or a file drop doesn't give you a protocol choice. The list is still useful for your side of the boundary, but it won't change the transport.

It also has a cost. Seven rows for every integration on a large landscape is a lot of writing, and the rows start to look alike. When that happens I'd write the list once per boundary type (partner API, cross-domain events, device telemetry) and have each ADR point to it, adding only the rows that differ.

I don't have numbers on how many incidents this prevents, and I won't make any up. What I can say is that each row in the table maps to a pattern the guide treats as standard: idempotent consumers, DLQs with owners, partition keys, compatibility modes, sagas. Skipping the row usually means skipping the pattern.

## Try this on Monday

You don't need a new process. Pick one integration and run the habit once:

1. Pick one integration that's being designed right now, or one that paged someone recently.
2. Write the seven failure modes as rows, before anyone writes the protocol name. Fill in what happens and what you'd do.
3. Add the 3am row: who runs the broker or the endpoint, and have they done it in production before.
4. Walk the decision flow from the repo and check whether its candidate survives your rows.
5. Move the rows into the Consequences section of the ADR, next to the decision they justify.

Then look at which rows you couldn't fill in. Those are the conversations the team hasn't had yet, and it's cheaper to have them in a review than during an incident.

## Wrapping up

Protocol debates are fun and mostly beside the point. The questions that decide an integration are what happens when the other side is down, slow, repeated, reordered, broken, changed or half finished, and whether the people on call can deal with it. Write those down first, keep them in the ADR, and the protocol choice usually becomes the easy part.

My question for you: which of the seven failure modes does your team tend to discover in production instead of in design? Hit reply or drop a comment. I read every one.

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

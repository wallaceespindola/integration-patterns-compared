<!--
Medium metadata
Tags: Software Architecture, Microservices, System Design, Event Driven Architecture, API
Meta description: There is no best integration protocol, only the best fit per interaction. Why coupling, queries, commands and events matter more than picking one winner.
-->

# Why are we still looking for the best integration protocol?

*REST, gRPC, Kafka, webhooks, MCP. The real question was never which one wins, it's which one fits this interaction and what it couples*

![Purple and violet light trails crossing on a dark background, with the words Best fit wins](banner.png)

*By [Wallace Espindola](https://www.linkedin.com/in/wallaceespindola/), Solution Architect | [GitHub](https://github.com/wallaceespindola/) | [LinkedIn](https://www.linkedin.com/in/wallaceespindola/)*

---

**TL;DR:** Asking for the best integration protocol is the wrong question. Each interaction has its own consumer, coupling and failure modes, so the useful answer is the best fit per interaction, written down in an ADR, and most real systems end up combining several styles.

There is a question that shows up in a lot of architecture discussions, usually early, usually from someone who wants to save the team some pain later: which protocol should we standardize on? Sometimes it's phrased as a preference ("we're a REST shop"), sometimes as a bet on the future ("everything should be events"), and lately as a new arrival ("should all of this go through MCP now?").

I understand the instinct. One protocol means one set of libraries, one way to secure things, one mental model for new joiners. It sounds like discipline. My view is that it's the wrong question, and that asking it repeatedly is a sign we haven't agreed on what we're actually choosing.

There is no best protocol. There is only the best fit for a given interaction. I put my reasoning, the contracts and a small set of runnable reliability examples in a companion repository, [integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared). This article is the opinion piece behind it: why I think the search for a winner keeps failing, and what I'd rather we argued about.

## The question sounds reasonable

Part of why the question survives is that the protocols really are different, and the differences are easy to list. gRPC uses Protocol Buffers over HTTP/2 and gives you generated clients and streaming. REST works with any tool that speaks HTTP and plays well with caches. Kafka keeps a log you can replay. MQTT is built for devices on bad networks. You can line them up in a comparison table, and the [repo's context document](https://github.com/wallaceespindola/integration-patterns-compared/blob/main/docs/context.md) has exactly such a table.

The trouble starts when the table gets read as a ranking. A feature list tells you what each protocol can do. It doesn't tell you what your interaction needs. Low latency, replay, browser support and loose coupling are all good things, and no single protocol gives you all of them, because some of them pull against each other.

So the first thing I try to do in these discussions is move the unit of the decision. You don't choose a protocol for a system. You choose one for an interaction: this consumer, asking for this thing, under this latency budget, across this trust boundary. A system has dozens of interactions, and they rarely want the same answer.

## Coupling is six things, not one

The word that does the most damage in these debates is "coupling", used as if it were one dial. Someone says Kafka is loosely coupled and REST is tightly coupled, and the room nods. I don't think that's wrong, exactly. I think it's too coarse to help.

Coupling has at least six dimensions, and it pays to look at each one separately:

- **Temporal:** do both sides have to be up at the same time? REST, gRPC and SOAP say yes. Queues, event streams and batch files say no.
- **Location:** does the caller need to know where the callee lives? A point-to-point URL does. A broker topic or service discovery hides it.
- **Format:** do both sides depend on the same schema? A shared database table or CDC on raw tables is tight. A published contract with compatibility rules is looser.
- **Semantic:** does the caller know what the callee will do? Commands and RPC do. Events ("this happened") don't.
- **Platform:** must both sides use the same language or stack? tRPC, Java RMI and JMS clients tie you to one. HTTP, AMQP 1.0, MQTT and Protobuf don't.
- **Deployment:** do changes have to ship together? Shared libraries with models and a tRPC monorepo push you there. Versioned contracts and tolerant readers keep you apart.

Once you split it like this, the "Kafka is loose" claim falls apart a little. Kafka removes temporal and location coupling. But if you publish raw table changes as your public contract, you've kept format coupling at its tightest, and every consumer now knows your column names. A REST call is temporally coupled, yet with a published OpenAPI contract, additive changes and tolerant readers it can be quite loose on format and deployment.

That's the point I keep coming back to. Every protocol choice trades some dimensions for others, so the useful question is which coupling this interaction can afford.

## Queries, commands and events are different conversations

The second thing that gets lost is what kind of message is being sent. I find it useful to sort every interaction into one of three shapes before naming any technology.

A **query** asks for data and changes nothing. A **command** asks a specific receiver to do something, and that receiver can say no. An **event** states a fact that already happened, and the publisher doesn't know or care who reacts.

These shapes map to styles fairly naturally. Queries fit request and response: the caller needs the answer to continue. Commands fit queues: one receiver, work that can wait, retries and a dead-letter queue when it fails. Events fit publish and subscribe or a log: many consumers, now and later, possibly replaying history.

Mixing them up is a frequent design smell. The example I like best is the `PleaseSendEmail` event. It's published on a topic, it looks like an event, but it expects exactly one reaction from exactly one service. That's a command in disguise. You've taken on the costs of pub/sub (no answer, eventual consistency, a broker to run) and kept the semantic coupling of a command. If nobody sends the email, nobody finds out, because events don't have an owner on the receiving side.

The cleaner version is either an explicit command on a queue owned by the notification service, or a real event like `OrderPlaced`, after which the notification service decides on its own that an order deserves an email.

Here is what that real event looks like in the repo, in a CloudEvents 1.0 envelope (the full file, `examples/contracts/order-placed.cloudevent.json`):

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

What I like about it is what it doesn't say. There is no "send an email", no "reserve stock", no list of who should care. It states a fact, it carries a version in its type and an ID that consumers can dedupe on, and it leaves the reactions to the teams that own them. Notice also that this envelope travels the same way over Kafka or a webhook. The contract is doing more work than the transport.

## One protocol everywhere is an anti-pattern

So far this has been about nuance. Here I'll be blunter: forcing one protocol on every interaction is an anti-pattern, and the repo's context lists it as one, next to the distributed monolith and retry storms.

Take "REST everywhere" seriously and you tend to end up with long synchronous chains. Availability multiplies along those chains. If one request depends on five services at 99.9% each, the chain's ceiling is about 99.5%. Every hop you add lowers it again, and none of those services did anything wrong. This is how a distributed monolith happens: services that deploy separately but can't work unless all of them are up.

Take "Kafka everywhere" seriously and you hit the opposite problem. Low-volume work queues with per-message retries fit a queue better than a partitioned log. Queries that a user is waiting on don't belong on a topic at all. And you've signed up to run, or pay for, a streaming platform for interactions that a single HTTP call would have handled.

"gRPC everywhere" runs into the browser, which doesn't speak it natively without gRPC-Web or a proxy. It also runs into partners, who generally want something they can call with curl and read in an OpenAPI document.

The newest version of the question is about AI agents. MCP is a good answer for giving assistants and agents access to tools and data in a standard way. It is not a reason to route service-to-service traffic through an agent protocol. The default the repo suggests is an MCP server in front of existing APIs, with least-privilege tools, which is itself an argument for combining styles.

Each of these protocols is very good at the interactions it was designed for, which is why using one for everything hurts.

![Highway interchange at night with light trails flowing across several elevated roads](images/highway-light-trails.jpg)

*Photo by [Dawid Tkocz](https://unsplash.com/@dawidtkocz) on [Unsplash](https://unsplash.com/photos/busy-highway-interchange-with-light-trails-at-night-oF96zsr-VsM)*

## What a real system looks like

If you set the "which one" question aside and design interaction by interaction, a typical system ends up with several styles side by side. The reference architecture in the repo is an online store, and I find it a useful sanity check:

![Reference architecture for an online store: browser, mobile app and AI assistant reach an API gateway; a BFF serves REST or GraphQL and pushes status over SSE; an MCP server calls the gateway with scoped REST; the BFF calls the order service over gRPC, which calls inventory over gRPC; orders and an outbox share one database, CDC or a relay publishes to a Kafka event backbone, and payments, shipping and the analytics lake consume from it; shipping sends signed webhooks to a marketplace partner](diagrams/reference-architecture.png)

Read it as a list of interactions rather than a list of technologies:

- The browser asks for data and needs the answer now, so it talks REST or GraphQL through a BFF behind a gateway.
- The BFF calls the order service over gRPC, inside the platform, where both sides share a contract and latency matters.
- The order service commits the order and an outbox row in one local transaction. CDC or a relay publishes `OrderPlaced` to Kafka, and payments, shipping and analytics react on their own schedule.
- The customer waits for status, so the BFF pushes updates over SSE instead of making the browser poll.
- A marketplace partner gets signed webhooks, because partners need something they can receive over plain HTTP and verify.
- An AI assistant reaches the same orders API through an MCP server with scoped tools, not through a back door.

That's at least six styles in one diagram, and I'd defend each of them with a reason that comes from the interaction rather than from a feature list.

The same thing happens in very different domains. An IoT telemetry platform has devices publishing over MQTT to a regional broker, a bridge forwarding telemetry to Kafka, alerts going out through webhooks and dashboards subscribing over WebSockets. A B2B SaaS platform pairs a public REST API with outbound webhooks, nightly bulk exports as files and an event backbone between internal domains. Each of them picked a fit per boundary.

## Where I'm less sure

I want to be fair to the people asking for one protocol, because they're not wrong about everything.

Operational cost is real. A broker you can't run at 3am is worse than a simpler synchronous design, and self-hosting Kafka, RabbitMQ or an MQTT broker is a product in itself: upgrades, capacity, security, disaster recovery. If the team has never operated a broker, "use a queue for commands" may be the right design and the wrong decision for this quarter. I don't have a clean rule for that trade-off. I lean toward managed offerings when they exist, but cost at scale, data residency or latency can justify running it yourself.

Skills are real too. Every additional style is something the team has to learn, test, secure and monitor. I'd rather have three styles the team understands than seven they half understand. So my position is to use as many styles as the interactions need and to add none without a reason.

And there are cases where standardizing is plainly right, inside a boundary. Within one bounded context, direct calls with one RPC style are usually the sensible default. Across a whole organization, a default per boundary (REST and OpenAPI for public APIs, integration events between domains, MCP for agents) gives teams a starting point without pretending one answer fits everything. That's a standard, just at a different level than "one protocol".

Where I'm least sure is how to keep the combination governable as it grows. Topic sprawl, overlapping gateways and inconsistent contracts are the risks of a mixed setup. I think the answer is in contracts and catalogs with a named owner per contract, but a catalog only helps while someone keeps it current, and I don't have a recipe for that.

## What I'd standardize instead

If one protocol is the wrong thing to standardize, something else should take its place. Three things, in my view.

**Contracts.** OpenAPI for REST, Protobuf for gRPC, GraphQL SDL, AsyncAPI for events, CloudEvents as the envelope, a schema registry where it fits. Contracts are what let both sides evolve independently. Standardize how they're written, reviewed and checked for breaking changes in CI, and the choice of transport becomes far less risky.

**Reliability patterns.** Reliability comes from patterns, not protocols: the transactional outbox instead of dual writes, idempotent consumers, retries with backoff only for idempotent operations, timeouts on every call, circuit breakers, dead-letter queues with an owner. These apply no matter which protocol carries the message. The repo has small Java 25 versions of the outbox, the idempotent consumer, the retry and webhook signature checks, which you can run with `make test`.

**Decisions on paper.** Each significant integration choice gets an Architecture Decision Record: the consumers, the latency budget, the consistency need, the options considered, the decision and its consequences. The repo has a filled-in one, `docs/adr/ADR-001-order-placed-events.md`, which compares synchronous REST calls, a queue with one command per consumer and an `OrderPlaced` event on Kafka, and records why the event won for that interaction and what would make the team revisit it. I like that last part most: an ADR that names its own expiry condition is the opposite of "we're a Kafka shop".

## Wrapping up

The search for the best integration protocol keeps coming back because it promises to make one hard decision once. I don't think that decision exists. Here is where I've landed:

- There is no best protocol, only the best fit for a given interaction: its consumer, its latency budget, its consistency need and the trust boundary it crosses.
- Coupling is not one property. Temporal, location, format, semantic, platform and deployment coupling move independently, and every protocol choice trades some for others.
- Queries, commands and events are different conversations. A `PleaseSendEmail` event is a command in disguise, and it inherits the costs of both.
- One protocol everywhere is an anti-pattern. Synchronous chains multiply unavailability, and a log used as a task queue is the wrong tool for that job.
- Real systems combine styles: REST or GraphQL at the edge, gRPC inside, events between domains, SSE for the UI, webhooks for partners, MCP for agents.
- What deserves standardizing is contracts, reliability patterns and written decisions, not the wire.

I'm curious where you stand. Has your team ever settled on one protocol, and did it hold once partners, browsers or AI agents showed up? Which coupling dimension bit you hardest? And if you think I'm wrong about standardizing, I'd like to hear the case. Let me know in the comments.

---

**Examples repository:** <https://github.com/wallaceespindola/integration-patterns-compared>

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

# Integration Patterns Compared

![Integration Patterns Compared](docs/images/banner.png)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Docs](https://img.shields.io/badge/docs-Markdown-blue.svg)](docs/context.md)
[![Topic](https://img.shields.io/badge/topic-system%20integration-purple.svg)](docs/context.md)
[![Java](https://img.shields.io/badge/Java-25-orange.svg)](examples/java-reliability)
[![CI](https://github.com/wallaceespindola/integration-patterns-compared/actions/workflows/ci.yml/badge.svg)](https://github.com/wallaceespindola/integration-patterns-compared/actions/workflows/ci.yml)
[![Docs](https://github.com/wallaceespindola/integration-patterns-compared/actions/workflows/docs.yml/badge.svg)](https://github.com/wallaceespindola/integration-patterns-compared/actions/workflows/docs.yml)

A solution architect's guide to system integration design: how to choose integration styles from quality
attributes, coupling, consistency and failure modes, and how to compose them into a coherent architecture.

It pairs a **decision framework** (trade-offs, topologies, defaults by boundary, anti-patterns, reference
architectures, ADR template) with a **catalog** of protocols and patterns: REST, gRPC, GraphQL, SOAP, JSON-RPC,
tRPC, WebSockets, SSE, webhooks, message queues, event streaming, MQTT, NATS, CDC, batch file transfer, and
AI-era protocols such as MCP and A2A.

There is no best protocol, only the best fit for a given interaction.

## What is inside

| Path                                                       | Content                                                                                            |
| ---------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| [`docs/context.md`](docs/context.md)                       | Article brief, architect decision framework, pattern catalog, comparison table, decision guide     |
| [`docs/glossary.md`](docs/glossary.md)                     | Every acronym used in the repo, expanded and explained                                             |
| [`docs/adr/`](docs/adr/)                                   | A filled-in Architecture Decision Record for an integration choice                                 |
| [`docs/diagrams/`](docs/diagrams/)                         | Decision flow, sync vs async, reference architecture, outbox and webhook sequences (sources + PNG) |
| [`examples/contracts/`](examples/contracts/)               | OpenAPI, Protobuf, AsyncAPI, CloudEvents and MCP tool examples                                     |
| [`examples/java-reliability/`](examples/java-reliability/) | Java 25 outbox, relay, idempotent consumer, retry with jitter, webhook signatures, with tests      |
| [`docs/presentations/`](docs/presentations/)               | Talk deck (Marp source, PDF, editable PPTX)                                                        |

## Architecture design choices covered

| Topic                    | Examples                                                                              |
| ------------------------ | ------------------------------------------------------------------------------------- |
| Decision drivers         | Latency, availability, scalability, consistency, auditability, interoperability, cost |
| Coupling dimensions      | Temporal, location, format, semantic, platform, deployment                            |
| Core trade-offs          | Sync vs async, commands vs events, orchestration vs choreography, push vs pull        |
| Consistency and delivery | Eventual consistency, outbox, sagas, at-least-once with idempotency, ordering by key  |
| Contracts and evolution  | Contract-first, versioning, schema compatibility, consumer-driven contracts           |
| Topologies               | Point-to-point, ESB, API-led, gateway + BFF, event mesh, service mesh, data mesh      |
| Build vs buy             | Frameworks (Camel, Spring Integration), iPaaS, managed cloud brokers                  |
| Failure modes            | Cascades, lag, duplicates, poison messages, schema breaks, partial failures           |
| Anti-patterns            | Distributed monolith, dual writes, shared database, logic in the pipes, retry storms  |
| Reference architectures  | E-commerce, IoT, B2B SaaS, AI assistant platform, legacy modernization                |

## Patterns covered

| Category                     | Patterns                                                                      |
| ---------------------------- | ----------------------------------------------------------------------------- |
| Synchronous request/response | REST, gRPC (and Connect RPC), GraphQL, SOAP, JSON-RPC, tRPC                   |
| Real-time and push           | WebSockets, Server-Sent Events, Webhooks, Long polling, WebTransport          |
| Asynchronous messaging       | Message queues (AMQP, JMS, SQS), Event streaming (Kafka), MQTT, NATS          |
| Data integration             | Change Data Capture, Batch/file transfer, Shared database (anti-pattern)      |
| AI and agents                | MCP (Model Context Protocol), A2A (Agent2Agent)                               |
| Cross-cutting                | OpenAPI, AsyncAPI, CloudEvents, Outbox, Saga, Idempotency, DLQ, OpenTelemetry |

## Run the examples

The Java module needs only JDK 25 and Maven: it uses in-memory H2, so there is no Docker or broker to start.

```bash
make test       # mvn -B verify in examples/java-reliability
make check      # Markdown lint, offline link check and tests
make diagrams   # re-render diagram sources to PNG
make slides     # export the talk to PDF and PPTX
```

![Decision flow from interaction to integration style](docs/diagrams/decision-flow.png)

## Quick decision guide

| If you need...                                 | Start with                            |
| ---------------------------------------------- | ------------------------------------- |
| Public or partner API                          | REST + OpenAPI, webhooks for events   |
| Low-latency internal service calls             | gRPC or Connect RPC                   |
| Flexible data fetching for many UI screens     | GraphQL (BFF or federation)           |
| Server push to browsers                        | SSE (one-way) or WebSockets (two-way) |
| Work that must survive outages                 | Message queue                         |
| Many consumers, replay, event-driven design    | Event streaming (Kafka)               |
| Constrained devices, unreliable networks       | MQTT                                  |
| Propagate database changes without dual writes | CDC + transactional outbox            |
| Large volume, latency tolerant                 | Batch/file transfer                   |
| Expose systems to AI agents                    | MCP server with least-privilege tools |

See [`docs/context.md`](docs/context.md) for the full comparison table, strengths, risks and modern tooling for
each pattern.

## Support

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-support-orange?logo=buy-me-a-coffee)](https://www.buymeacoffee.com/wallace.espindola)
[![Star on GitHub](https://img.shields.io/badge/Star%20on-GitHub-black?logo=github)](https://github.com/wallaceespindola/integration-patterns-compared)

![Stars](https://img.shields.io/github/stars/wallaceespindola/integration-patterns-compared?style=social)
![Forks](https://img.shields.io/github/forks/wallaceespindola/integration-patterns-compared?style=social)
![Watchers](https://img.shields.io/github/watchers/wallaceespindola/integration-patterns-compared?style=social)
![Issues](https://img.shields.io/github/issues/wallaceespindola/integration-patterns-compared)
![Last commit](https://img.shields.io/github/last-commit/wallaceespindola/integration-patterns-compared)

If this comparison helped you pick the right integration style, a star helps others find it.

## Author

**Wallace Espindola**, Solution Architect

- Email: [wallace.espindola@gmail.com](mailto:wallace.espindola@gmail.com)
- LinkedIn: [linkedin.com/in/wallaceespindola](https://www.linkedin.com/in/wallaceespindola/)
- GitHub: [github.com/wallaceespindola](https://github.com/wallaceespindola/)

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE) for details.

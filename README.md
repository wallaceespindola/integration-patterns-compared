# Integration Patterns Compared

![Integration Patterns Compared](docs/images/banner.png)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Docs](https://img.shields.io/badge/docs-Markdown-blue.svg)](docs/context.md)
[![Topic](https://img.shields.io/badge/topic-system%20integration-purple.svg)](docs/context.md)

A practical, architect-level comparison of system integration protocols and patterns: REST, gRPC, GraphQL, SOAP,
JSON-RPC, tRPC, WebSockets, SSE, webhooks, message queues, event streaming, MQTT, NATS, CDC, batch file transfer,
and AI-era protocols such as MCP and A2A.

There is no best protocol, only the best fit for a given interaction. This repository helps you choose by
latency, coupling, direction, delivery guarantees, contracts and operational cost.

## What is inside

| Path                                 | Content                                                                        |
| ------------------------------------ | ------------------------------------------------------------------------------ |
| [`docs/context.md`](docs/context.md) | Full reference: article brief, every pattern, comparison table, decision guide |
| [`docs/images/`](docs/images/)       | Project banner and diagrams                                                    |

## Patterns covered

| Category                     | Patterns                                                                      |
| ---------------------------- | ----------------------------------------------------------------------------- |
| Synchronous request/response | REST, gRPC (and Connect RPC), GraphQL, SOAP, JSON-RPC, tRPC                   |
| Real-time and push           | WebSockets, Server-Sent Events, Webhooks, Long polling, WebTransport          |
| Asynchronous messaging       | Message queues (AMQP, JMS, SQS), Event streaming (Kafka), MQTT, NATS          |
| Data integration             | Change Data Capture, Batch/file transfer, Shared database (anti-pattern)      |
| AI and agents                | MCP (Model Context Protocol), A2A (Agent2Agent)                               |
| Cross-cutting                | OpenAPI, AsyncAPI, CloudEvents, Outbox, Saga, Idempotency, DLQ, OpenTelemetry |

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

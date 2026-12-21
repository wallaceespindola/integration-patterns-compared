# Glossary

Every acronym used in this repository's Markdown files (README, `CLAUDE.md`, `docs/`, the articles and the slides),
with what it means here. Keep it sorted and add a row whenever a new acronym appears.

| Acronym | Stands for                                                           | In this project                                                                                |
| ------- | -------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| A2A     | Agent2Agent Protocol                                                 | Open protocol for agents to discover each other and delegate tasks (context.md 6.2)            |
| ACL     | Access control list                                                  | Broker and topic permissions (Kafka ACLs, MQTT topic ACLs)                                     |
| ADR     | Architecture Decision Record                                         | Where each integration choice is recorded; see `docs/adr/` and the template in context.md 1.12 |
| AI      | Artificial intelligence                                              | AI assistants and agents as a new consumer class of integrations                               |
| AMQP    | Advanced Message Queuing Protocol                                    | Broker protocol: 0-9-1 (RabbitMQ) and 1.0 (OASIS standard)                                     |
| API     | Application programming interface                                    | The contract a system exposes, over REST, gRPC, GraphQL or events                              |
| AS2     | Applicability Statement 2                                            | Secure B2B file exchange over HTTP, often mandated with EDI                                    |
| AWS     | Amazon Web Services                                                  | Cloud provider; SQS, SNS, Step Functions, IoT Core and DMS appear as managed options           |
| B2B     | Business-to-business                                                 | Partner integrations (webhooks, files, EDI)                                                    |
| BFF     | Backend-for-Frontend                                                 | An API layer tailored to one client type (web, mobile)                                         |
| CDC     | Change Data Capture                                                  | Streaming row changes from a database's transaction log, used to publish the outbox            |
| CI      | Continuous integration                                               | The pipeline where contract lint, breaking-change checks and tests run                         |
| CNCF    | Cloud Native Computing Foundation                                    | Hosts gRPC, CloudEvents and OpenTelemetry                                                      |
| CPU     | Central processing unit                                              | Cost of parsing text payloads at high volume                                                   |
| CRM     | Customer relationship management                                     | Example SaaS system that sends webhooks                                                        |
| CRUD    | Create, read, update, delete                                         | Basic resource operations; "CRUD event leakage" is an anti-pattern                             |
| CSV     | Comma-separated values                                               | Common batch file format                                                                       |
| DB      | Database                                                             | Shorthand in diagrams and tables                                                               |
| DLQ     | Dead-letter queue                                                    | Where messages go after repeated processing failures; needs an owner and a replay procedure    |
| DMS     | Database Migration Service                                           | AWS service that can stream CDC changes                                                        |
| DNS     | Domain Name System                                                   | Name resolution, mentioned for service location                                                |
| DR      | Disaster recovery                                                    | Operating a self-hosted broker includes DR planning                                            |
| EDI     | Electronic Data Interchange                                          | Structured B2B document exchange standards                                                     |
| EIP     | Enterprise Integration Patterns                                      | Hohpe and Woolf's messaging pattern catalog                                                    |
| ELT     | Extract, load, transform                                             | Load raw data first, transform in the warehouse                                                |
| ESB     | Enterprise service bus                                               | Central hub that routes and transforms; risks logic in the pipes                               |
| ETL     | Extract, transform, load                                             | Classic batch data integration                                                                 |
| GCS     | Google Cloud Storage                                                 | Object storage target for batch files                                                          |
| HMAC    | Hash-based message authentication code                               | Signs webhook payloads (HMAC-SHA256 in Standard Webhooks)                                      |
| HTML    | HyperText Markup Language                                            | The WHATWG HTML standard defines Server-Sent Events                                            |
| HTTP    | Hypertext Transfer Protocol                                          | Transport for REST, GraphQL, SSE, webhooks, MCP and A2A                                        |
| HTTPS   | HTTP Secure                                                          | HTTP over TLS; required for webhooks and remote agents                                         |
| ID      | Identifier                                                           | Message IDs, order IDs, correlation IDs, idempotency keys                                      |
| IETF    | Internet Engineering Task Force                                      | Publishes RFCs such as RFC 6455 and RFC 9457                                                   |
| IoT     | Internet of Things                                                   | Devices and telemetry, usually over MQTT                                                       |
| JDBC    | Java Database Connectivity                                           | The Java examples use plain JDBC on H2                                                         |
| JDK     | Java Development Kit                                                 | JDK 25 runs the examples                                                                       |
| JMS     | Jakarta (formerly Java) Message Service                              | Java messaging API                                                                             |
| JSON    | JavaScript Object Notation                                           | Default text payload for REST, events, JSON-RPC and MCP                                        |
| L4      | Layer 4 (transport)                                                  | Connection-level load balancing, a poor fit for long-lived HTTP/2 gRPC connections             |
| L7      | Layer 7 (application)                                                | Request-level load balancing that spreads gRPC calls                                           |
| LLM     | Large language model                                                 | Streams tokens to clients over SSE                                                             |
| LSP     | Language Server Protocol                                             | Editor protocol built on JSON-RPC                                                              |
| MCP     | Model Context Protocol                                               | Open protocol connecting AI applications to tools, resources and prompts (context.md 6.1)      |
| MFT     | Managed file transfer                                                | Governed file exchange for batch integrations                                                  |
| MIT     | Massachusetts Institute of Technology                                | The MIT License this repository uses                                                           |
| MQTT    | Message Queuing Telemetry Transport                                  | Lightweight pub/sub for devices and unreliable networks                                        |
| OASIS   | Organization for the Advancement of Structured Information Standards | Publishes AMQP 1.0, MQTT 5 and WS-Security                                                     |
| OIDC    | OpenID Connect                                                       | Identity layer on OAuth2 for HTTP APIs                                                         |
| PDF     | Portable Document Format                                             | Speaker Deck upload format for the talk                                                        |
| PNG     | Portable Network Graphics                                            | Rendered diagrams                                                                              |
| PPTX    | PowerPoint Open XML presentation                                     | Editable talk deck for Google Slides and Keynote                                               |
| QoS     | Quality of Service                                                   | MQTT delivery levels 0, 1 and 2                                                                |
| QUIC    | QUIC (originally Quick UDP Internet Connections)                     | Transport under HTTP/3 and WebTransport                                                        |
| REST    | Representational State Transfer                                      | Resource-oriented HTTP API style, the default at public edges                                  |
| RFC     | Request for Comments                                                 | IETF specifications (RFC 6455 WebSockets, RFC 9457 Problem Details)                            |
| RMI     | Remote Method Invocation                                             | Java-only RPC, an example of platform coupling                                                 |
| RPC     | Remote procedure call                                                | Call style behind gRPC, JSON-RPC and tRPC                                                      |
| S3      | Simple Storage Service                                               | AWS object storage for batch exports                                                           |
| SASL    | Simple Authentication and Security Layer                             | Broker authentication (Kafka)                                                                  |
| SDK     | Software development kit                                             | Client libraries; proprietary SDKs raise platform coupling                                     |
| SDL     | Schema Definition Language                                           | GraphQL's schema language                                                                      |
| SFTP    | SSH File Transfer Protocol                                           | Secure file transfer for batch integration                                                     |
| SHA256  | Secure Hash Algorithm, 256-bit                                       | Hash used inside HMAC-SHA256 webhook signatures                                                |
| SLA     | Service level agreement                                              | Commitments that drive boundary and protocol choices                                           |
| SMTP    | Simple Mail Transfer Protocol                                        | One of SOAP's possible transports                                                              |
| SNS     | Simple Notification Service                                          | AWS pub/sub service                                                                            |
| SOAP    | Simple Object Access Protocol                                        | XML messaging with WSDL contracts, mostly legacy and partner-mandated                          |
| SQS     | Simple Queue Service                                                 | AWS managed queue                                                                              |
| SSE     | Server-Sent Events                                                   | One-way server-to-client stream over HTTP; used for LLM streaming and MCP                      |
| SSRF    | Server-side request forgery                                          | Risk when accepting webhook registration URLs                                                  |
| STOMP   | Simple Text Oriented Messaging Protocol                              | Messaging frames over WebSockets (Spring)                                                      |
| TCP     | Transmission Control Protocol                                        | Transport under HTTP/1.1, HTTP/2, WebSockets and MQTT                                          |
| TL;DR   | Too long; didn't read                                                | The one-paragraph summary at the top of each article                                           |
| TLS     | Transport Layer Security                                             | Encryption in transit; mTLS for service identity                                               |
| TS      | TypeScript                                                           | tRPC contracts are TypeScript types                                                            |
| UI      | User interface                                                       | Front ends that consume APIs and push streams                                                  |
| URI     | Uniform Resource Identifier                                          | URI versioning for REST                                                                        |
| URL     | Uniform Resource Locator                                             | Webhook endpoints, point-to-point addresses                                                    |
| UUID    | Universally unique identifier                                        | IDs for orders, outbox rows and idempotency keys                                               |
| UX      | User experience                                                      | Making eventual consistency visible ("processing")                                             |
| W3C     | World Wide Web Consortium                                            | Publishes SOAP 1.2 and WebTransport                                                            |
| WAL     | Write-ahead log                                                      | PostgreSQL transaction log that CDC reads                                                      |
| WHATWG  | Web Hypertext Application Technology Working Group                   | Maintains the HTML standard, including SSE                                                     |
| WS      | Web Services (WS-\*) or WebSocket                                    | WS-Security and related SOAP standards; "Via WS" in tables means over WebSockets               |
| WSDL    | Web Services Description Language                                    | SOAP contract format                                                                           |
| XA      | eXtended Architecture                                                | X/Open distributed transaction standard (two-phase commit)                                     |
| XML     | Extensible Markup Language                                           | SOAP and some batch payloads                                                                   |
| XSD     | XML Schema Definition                                                | Schema for SOAP and XML payloads                                                               |
| XXE     | XML External Entity                                                  | XML parser attack to harden against                                                            |

Not acronyms, though they look like one: HTTP methods (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`), RFC 2119 keywords
(MUST, SHOULD, MAY, NOT), the schema registry mode `BACKWARD`, and product names such as NATS, EMQX, Apache CXF, H2,
.NET and Socket.IO.

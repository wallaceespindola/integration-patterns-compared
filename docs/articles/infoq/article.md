<!--
Meta description: AI agents arrive as a new, untrusted consumer class. Where MCP and A2A sit next to REST, gRPC, events and SSE, and how MCP servers act as least-privilege facades over existing APIs.
Tags: Model Context Protocol, Agent2Agent, AI agents, integration architecture, API security, server-sent events, workflow engines
-->

![Abstract aurora of light trails crossing in a dark sky, with the words Agents Join In](banner.jpg)

# Integration Architecture in the Agent Era: Where MCP and A2A Fit

**Key Takeaways**

- AI agents are best treated as a new, untrusted consumer class of the integration estate, which means they get the same contracts, authentication and rate limits as any other consumer, plus controls for the fact that a model decides which calls to make.
- The Model Context Protocol (MCP) standardizes how an agent reaches tools and data, and the Agent2Agent (A2A) protocol standardizes how one agent delegates a task to another, so neither replaces REST, gRPC or event streaming underneath them.
- An MCP server works well as a facade over existing APIs when it exposes a few coarse, task-oriented tools with least-privilege scopes instead of mirroring every endpoint.
- Tool output is untrusted input that can carry prompt injection, so validation, output sanitizing, per-user authorization and audit logs belong in the facade rather than in the model's instructions.
- Long-running agent work fits better on a workflow engine that reports progress through events than on a tool call that holds a connection open until the work is done.

---

*By Wallace Espindola, Solution Architect · [GitHub](https://github.com/wallaceespindola/) · [LinkedIn](https://www.linkedin.com/in/wallaceespindola/)*

**TL;DR:** AI agents do not need a new integration architecture. They need a new consumer class at the edge of the existing one: MCP for tools, A2A for delegation, SSE for streaming, plus the old disciplines of least privilege, auditing and asynchronous workflows applied to a caller that follows instructions it reads.

*Companion repository with the decision framework, contracts and ADR discussed here: [github.com/wallaceespindola/integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared)*

---

## A consumer that reads its own instructions

Most integration estates already serve several consumer classes. Browsers and mobile apps reach the edge through a gateway or a backend-for-frontend. Partners call public REST APIs and receive webhooks. Internal services talk over gRPC or exchange events on a broker. Analytics pulls changes through change data capture or batch exports. Each class comes with its own contracts, authentication and failure modes, and architects have settled defaults for each.

AI assistants and agents add a class that does not fit those defaults. An agent is a program whose next call is chosen by a language model at run time, based on a user's request and on whatever text the previous calls returned. It may call an order-status lookup, a shipment tracker and a content search in one conversation, in an order nobody wrote down in advance. It is also, by construction, a consumer that can be talked into things: anything it reads can influence what it does next.

The decision framework in the [companion repository](https://github.com/wallaceespindola/integration-patterns-compared) states the architectural stance in one line: treat agents as a new, untrusted consumer class. This article examines what that stance implies. It places the two protocols that have emerged for agents, MCP and A2A, next to the integration styles teams already run, explains why server-sent events returned to the mainstream with LLM streaming, and looks at how an MCP server can act as a controlled facade over existing APIs. It closes with the risks that change the design and the cases where the pattern does not apply. It does not compare agent frameworks or models, and it reports no adoption measurements of its own.

## Two protocols, two different jobs

The two protocols are often mentioned together, but they address different boundaries, and conflating them leads to awkward designs.

### MCP: an agent reaching tools and data

The [Model Context Protocol specification](https://modelcontextprotocol.io/specification/latest) (revision 2026-07-28, checked 2026-12-21) describes MCP as an open protocol between hosts (LLM applications), clients (connectors inside the host) and servers that provide context and capabilities. Messages are JSON-RPC 2.0. Servers can offer tools ("functions for the AI model to execute"), resources (context and data) and prompts (templated messages). Tools declare their parameters with JSON Schema, and clients discover them at run time through `tools/list` and invoke them through `tools/call`.

The [transport section](https://modelcontextprotocol.io/specification/latest/basic/transports) defines two standard bindings: stdio, for a server launched as a local subprocess of the client, and Streamable HTTP, for remote servers. In Streamable HTTP each client message is an HTTP POST to a single MCP endpoint, and the server answers each request with either one JSON object or an SSE stream scoped to that request. Remote authorization follows a subset of OAuth 2.1, described in the [authorization section](https://modelcontextprotocol.io/specification/latest/basic/authorization), where the MCP server acts as an OAuth resource server.

The protocol is young and still moving. Streamable HTTP was introduced in revision 2025-03-26 to replace the earlier HTTP plus SSE transport, and the [2026-07-28 changelog](https://modelcontextprotocol.io/specification/2026-07-28/changelog) removed protocol-level sessions and the `initialize` handshake, so every request now carries its own protocol version and capabilities. Governance has also shifted: in December 2025 Anthropic [donated MCP to the Agentic AI Foundation](https://www.anthropic.com/news/donating-the-model-context-protocol-and-establishing-of-the-agentic-ai-foundation), a directed fund under the Linux Foundation.

### A2A: an agent delegating to another agent

The [Agent2Agent protocol](https://a2a-protocol.org/latest/specification/) addresses a different boundary: one agent handing a task to another agent that may belong to a different team or vendor. The protocol was started by Google, and the Linux Foundation [launched the A2A project](https://linuxfoundation.org/press/linux-foundation-launches-the-agent2agent-protocol-project-to-enable-secure-intelligent-communication-between-ai-agents) in June 2025. In April 2026 the foundation [reported](https://www.linuxfoundation.org/press/a2a-protocol-surpasses-150-organizations-lands-in-major-cloud-platforms-and-sees-enterprise-production-use-in-first-year) the release of version 1.0, "its first stable specification", and described A2A as "complementary to the Model Context Protocol".

Three concepts in the specification (version 1.0, checked 2026-12-21) matter most to an architect. An **Agent Card** is a JSON document that describes an agent's identity, skills, endpoint and authentication requirements, published at `/.well-known/agent-card.json`. A **task** has an explicit lifecycle with states such as submitted, working, input required, auth required, completed, failed, canceled and rejected, so long-running work is part of the protocol from the start. And agents stay opaque: they collaborate "without needing access to each other's internal state, memory, or tools". The specification defines JSON-RPC, gRPC and HTTP+JSON bindings, streams updates over SSE and supports push notifications delivered as HTTP POST requests to a client-provided webhook URL.

### Placing them on the map

Neither protocol replaces anything underneath it. An MCP tool still has to reach an order service, a shipment tracker or a search index, and those keep their REST, gRPC or event contracts. The repository's default for the AI boundary reflects that: MCP servers in front of existing APIs, with A2A as the alternative when the job is delegation to another agent rather than access to a system.

![Diagram of an agent runtime in a model-driven, untrusted zone. It streams tokens to a chat UI over SSE, calls an MCP server over JSON-RPC 2.0 using stdio or Streamable HTTP, and delegates to a remote agent over A2A. The MCP server sits in a policy boundary and makes scoped calls to existing REST and gRPC services and starts processes on a workflow engine, which publishes progress events to an event backbone that reports status back to the agent.](diagrams/agent-landscape.jpg)

*Figure 1: Agents as a consumer class at the edge of an existing integration estate. Amber marks model-driven components, teal the policy boundary, indigo existing systems and green the event backbone.*

The repository's comparison table records MCP with the profile below, alongside the styles it sits next to:

| Style | Interaction | Direction | Contract | Typical use |
| --- | --- | --- | --- | --- |
| REST | Sync request/response | Client to server | OpenAPI | Public APIs, CRUD |
| gRPC | Sync and streaming | Bidirectional | `.proto` | Internal microservices |
| SSE | Persistent push | Server to client | None | Notifications, LLM streaming |
| Event stream | Async | Producer to many | Schema registry | Event-driven systems, CDC |
| MCP | Sync and streaming | Agent to tools | JSON Schema | AI tool access |

Read this way, MCP is one more row in the table. It has its own contract format and its own consumer, and it sits beside the others much as GraphQL sits beside REST at the edge.

## Why server-sent events came back

For years, SSE was the quieter option in real-time web design. WebSockets offered two-way communication, long polling worked everywhere and SSE was used mostly for notifications and progress feeds. LLM streaming changed its standing.

The reason is a close fit between the protocol and the workload. A model produces a response token by token, in one direction, over seconds. SSE is a one-way stream of text events over a plain HTTP response with the `text/event-stream` content type. It works through proxies, gateways and HTTP/2 multiplexing, and the browser's `EventSource` reconnects automatically and can resume with `Last-Event-ID`. A chat UI needs nothing more than that. The [Anthropic Messages API](https://platform.claude.com/docs/en/build-with-claude/streaming), for example, streams responses "using server-sent events (SSE)" when a request sets `"stream": true`, and MCP's Streamable HTTP transport uses SSE for request-scoped streams of progress notifications followed by the final result.

The 2026-07-28 MCP revision also removed stream resumability from Streamable HTTP: a broken response stream loses the in-flight request, and the client must re-issue it with a new request ID. That is a reasonable choice for short tool calls, and it reinforces a point that recurs in this article: work that must survive a dropped connection should not live inside one stream.

The familiar SSE costs still apply. The stream is server-to-client only and text only, HTTP/1.1 browsers limit connections per domain, and connection state at scale (fan-out, reconnection, authentication renewal) is the hard part, as it is for any push protocol. Keeping a broker or pub/sub backplane behind the push layer lets application services stay stateless.

## The MCP server as a facade, not a mirror

The most consequential design decision for agent access is the shape of the tools. The tempting approach is to generate one tool per REST endpoint from an existing OpenAPI document. That mirrors the API's granularity into the model's context and grants the agent every capability the API has.

The framework in the repository recommends the opposite: expose coarse, task-oriented tools over existing APIs rather than raw endpoints, and enforce least privilege, per-user authorization, audit logs and rate limits. The repository includes a minimal example of that shape, a read-only order status tool over an e-commerce orders API. Here is the complete tool definition, exactly as it appears in the repo:

```json
{
  "name": "get_order_status",
  "description": "Read-only. Returns the status of one order that belongs to the signed-in user.",
  "inputSchema": {
    "type": "object",
    "properties": {
      "orderId": {
        "type": "string",
        "description": "Order identifier, for example order-42"
      }
    },
    "required": ["orderId"],
    "additionalProperties": false
  }
}
```

Three properties of this definition carry the design. The tool does one task a user would ask for, not one operation an API happens to offer. The description states the scope in plain words ("read-only", "one order that belongs to the signed-in user"), which is what the model uses to decide when to call it. And the schema accepts exactly one string and nothing else (`additionalProperties: false`), which narrows what a confused or manipulated model can send.

None of this is enforcement on its own. A description is text the model reads, and the MCP specification is explicit that clients "MUST consider tool annotations to be untrusted unless they come from trusted servers". The guarantees have to come from the server side, which is why the facade matters. The [tools section](https://modelcontextprotocol.io/specification/latest/server/tools) of the specification requires servers to "validate all tool inputs", "implement proper access controls", "rate limit tool invocations" and "sanitize tool outputs". It also allows the tool list itself to "vary by the authorization presented on the request", so a token with narrow scopes can see only the tools those scopes permit.

![Sequence diagram of one tool call. The user asks the agent host about order-42. The host sends tools/call get_order_status with a bearer token whose audience is the MCP server. The server validates token audience and scope, validates the input against the input schema and reads order-42 from the orders API on behalf of the user. If the order belongs to another user the API returns 403 or 404 and the server returns a tool error. Otherwise the server sanitizes and trims the output and returns a structured result. The server writes who, which tool, which arguments and the outcome to an audit log, and the host treats the tool output as data, not as instructions.](diagrams/guarded-tool-call.jpg)

*Figure 2: One guarded tool call. The model chooses the call, and the server decides what it may do.*

The authorization model reinforces the same boundary. According to the specification, MCP servers must validate that access tokens "were issued specifically for them as the intended audience", and they "MUST NOT accept or transit any other tokens". In practice that rules out the shortcut of forwarding the user's token for the facade straight to the downstream API. The facade needs its own credentials for the call it makes, and the downstream API still checks ownership, as the 403 or 404 branch in Figure 2 shows. For local stdio servers the specification takes a different route: they "SHOULD NOT" use the OAuth flow and instead retrieve credentials from the environment, which makes the scope of those environment credentials the effective permission boundary.

![A data center floor with rows of server cabinets under trays of blue network cables, standing in for the existing systems behind an MCP facade](images/server-room-cabinets.jpg)

*Photo by [Taylor Vick](https://unsplash.com/@tvick) on [Unsplash](https://unsplash.com/photos/server-room-with-network-cabinets-aWslrFhs1w4)*

## Three risks that change the design

The facade pattern is a response to three risks that are specific to agents as consumers. Each one has a counterpart in older integration problems, but none of them is fully covered by existing practice.

### Prompt injection through tool output

A conventional API consumer parses a response and takes no instructions from it. An agent puts tool output into the model's context, where text that looks like an instruction can change the model's next action. A product review, a support ticket, a document title or a shipment note returned by a tool can all carry such text. The repository's framework puts it bluntly: assume tool outputs can carry prompt injection.

The mitigations are mostly about limiting what a successful injection can achieve. Read-only tools cannot be talked into writing. Narrow scopes limit what a write tool can touch. Sanitizing and trimming output at the facade reduces the attack surface, and the MCP specification asks clients to "validate tool results before passing to LLM". For operations with side effects, the specification's guidance that there "SHOULD always be a human in the loop with the ability to deny tool invocations" is the backstop. These measures reduce the damage of a successful injection without preventing one.

### Tool sprawl and its token cost

Every tool a client exposes adds its name, description and schema to the model's context. The repository's catalog lists "tool sprawl and token cost of large tool lists" among MCP's risks, and the problem compounds when a host aggregates several servers. The specification notes that tool names are unique only within one server and that clients aggregating tools "MAY encounter naming collisions", for which it suggests prefixing with a server identifier.

The architectural response resembles API governance more than anything new. Tools need owners, a catalog entry and a review before they ship, in the same way APIs and event topics do in a mature estate. A smaller set of task-oriented tools is easier for the model to choose from and easier for a reviewer to reason about.

### Auditing and authorization across agents

When a model chooses the calls, the audit trail becomes the main way to reconstruct what happened. MCP asks clients to "log tool usage for audit purposes", and the facade should record the same from its side: the user, the tool, the arguments and the outcome. The [2026-07-28 revision](https://modelcontextprotocol.io/specification/2026-07-28/changelog) also documents OpenTelemetry trace context propagation in request metadata, which lets a tool call join the same distributed trace as the downstream REST, gRPC and event traffic it causes.

Across agents, the picture is less settled. A2A requires clients to authenticate "using one of the schemes declared in the public" Agent Card, and requires HTTPS for HTTP-based bindings in production. It also warns that agents "MUST NOT treat the `TASK_STATE_AUTH_REQUIRED` state transition, by itself, as authorization for any particular operation". Even so, the repository's catalog lists trust, authorization and auditing across agents as open problems. Delegation chains that cross teams or vendors make it hard to answer a basic audit question: on whose behalf was this action taken?

## Long-running work belongs on a workflow engine

Agents are increasingly asked to do work that takes minutes or hours: rebook a set of delayed shipments, re-encode a media catalog, reconcile a supplier feed. Holding an HTTP request or an SSE stream open for that duration couples the agent's connection to the work and fails on the first network interruption, which the MCP revision discussed earlier makes explicit for Streamable HTTP.

The repository's reference architecture for an AI assistant platform takes the established route: the chat UI streams responses over SSE, the agent calls tools through MCP servers that wrap existing REST and gRPC APIs with least-privilege scopes, long-running tasks run on a workflow engine and report progress through events, and A2A delegates specialized tasks to other agents. The tool call starts a process and returns a handle. The workflow engine owns retries, timeouts and compensation, using the same saga and durable execution patterns (Temporal, Camunda or AWS Step Functions, for example) that teams already use for long-running business processes. Progress flows back as events, and the agent or the UI subscribes to them.

Both protocols are moving in the same direction. MCP moved tasks into an official extension in the 2026-07-28 revision, described as "asynchronous execution of long-running operations, with polling, mid-flight input, and durable handles". A2A builds the task lifecycle and webhook push notifications into its core. The protocols describe how agents talk about long-running work. The work itself still needs an engine that runs it reliably, with an outbox for publishing progress and idempotent consumers on the other side.

## Where the pattern does not fit

A facade with a few task-oriented tools is not always the right call. For a local developer tool that runs as a stdio server on one machine, with credentials scoped to that user, the OAuth flow and a separate policy layer add cost without much benefit. For internal experiments, a thin generated wrapper over a sandbox API can be acceptable, as long as it never reaches production data.

The pattern also costs design effort. Task-oriented tools mean someone has to decide which tasks matter, which is product work that no generator can do, and every new task is a change to a governed contract. Teams that expose agents to many systems will need a catalog and a review process for tools, which is overhead they may not have planned for.

Finally, the specifications are still moving. MCP's 2026-07-28 revision removed sessions, the `initialize` handshake and SSE resumability, and deprecated several features under a new lifecycle policy. A2A only reached its first stable specification in 2026. An architecture that puts a facade between agents and core systems absorbs that churn in one place, while one that lets agents call core systems directly spreads it everywhere.

## Conclusion

Agents arrive as one more consumer class, and the integration styles already in place stay where they are. MCP gives them a standard way to reach tools, A2A gives them a standard way to delegate to each other, and SSE carries their streamed output to users. Underneath, the order service, the shipment tracker and the event backbone keep their REST, gRPC and event contracts.

What changes is the edge. A consumer that reads its own instructions needs a facade that exposes tasks rather than endpoints, enforces authorization on the server side, treats every tool result as untrusted input and writes an audit trail. Work that outlives a connection goes to a workflow engine and reports through events. Each of these practices predates agents. What is new is the need to apply all of them, consistently, to a caller whose next move is chosen by a model.

## References

- Model Context Protocol, [Specification, revision 2026-07-28](https://modelcontextprotocol.io/specification/latest), checked 2026-12-21
- Model Context Protocol, [Transports](https://modelcontextprotocol.io/specification/latest/basic/transports) and [Streamable HTTP](https://modelcontextprotocol.io/specification/latest/basic/transports/streamable-http), revision 2026-07-28
- Model Context Protocol, [Authorization](https://modelcontextprotocol.io/specification/latest/basic/authorization), revision 2026-07-28
- Model Context Protocol, [Tools](https://modelcontextprotocol.io/specification/latest/server/tools), revision 2026-07-28
- Model Context Protocol, [Key changes in revision 2026-07-28](https://modelcontextprotocol.io/specification/2026-07-28/changelog)
- Anthropic, [Donating the Model Context Protocol and establishing the Agentic AI Foundation](https://www.anthropic.com/news/donating-the-model-context-protocol-and-establishing-of-the-agentic-ai-foundation), December 2025
- A2A Project, [Agent2Agent Protocol Specification, version 1.0](https://a2a-protocol.org/latest/specification/), checked 2026-12-21
- Linux Foundation, [Linux Foundation Launches the Agent2Agent Protocol Project](https://linuxfoundation.org/press/linux-foundation-launches-the-agent2agent-protocol-project-to-enable-secure-intelligent-communication-between-ai-agents), June 2025
- Linux Foundation, [A2A Protocol Surpasses 150 Organizations](https://www.linuxfoundation.org/press/a2a-protocol-surpasses-150-organizations-lands-in-major-cloud-platforms-and-sees-enterprise-production-use-in-first-year), April 2026
- Anthropic, [Streaming messages](https://platform.claude.com/docs/en/build-with-claude/streaming), Claude API documentation
- WHATWG, [HTML Living Standard: Server-sent events](https://html.spec.whatwg.org/multipage/server-sent-events.html)
- JSON-RPC Working Group, [JSON-RPC 2.0 Specification](https://www.jsonrpc.org/specification)
- Companion repository with the decision framework, contracts, ADR and diagrams: [github.com/wallaceespindola/integration-patterns-compared](https://github.com/wallaceespindola/integration-patterns-compared)

**Examples repository:** every example in this article (the MCP tool definition, the decision framework, the reference architectures and the contracts behind them) is in <https://github.com/wallaceespindola/integration-patterns-compared>.

Need more tech insights?<br>
Check out my GitHub, LinkedIn, and Speaker Deck.<br>
Happy coding!

Wallace Espindola, Solution Architect

GitHub: <https://github.com/wallaceespindola/><br>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/><br>
Speaker Deck: <https://speakerdeck.com/wallacese>

## About the author

**Wallace Espindola, Solution Architect**

Wallace Espindola is a senior software engineer and solution architect working across Java/Spring Boot and Python/FastAPI backends, cloud-native microservices on Kubernetes and OpenShift, and integration architecture. He maintains the open-source repository behind this article, a solution architect's guide to choosing and combining integration styles, from REST and gRPC to event streaming, MCP and A2A.

Contact: [LinkedIn](https://www.linkedin.com/in/wallaceespindola/) · [GitHub](https://github.com/wallaceespindola/) · [Speaker Deck](https://speakerdeck.com/wallacese)

---

**Publishing note**: This article is submitted for InfoQ's 4-week exclusive publishing window. It will not be cross-posted to other platforms until that window closes.

# CLAUDE.md

Guidance for Claude Code when working in this repository.

## What this repo is

A solution architect's guide to choosing and combining integration styles (REST, gRPC, GraphQL, webhooks, SSE,
WebSockets, queues, event streaming, MQTT, NATS, CDC, batch, MCP, A2A), plus one small Java module with tested
reliability patterns. It is also the single source of truth for an article series and a talk built from it.

`docs/context.md` is the source of truth for facts, terms and recommendations. Keep `README.md`, the articles and
the slides consistent with it. If an article needs a fact `docs/context.md` does not support, add it there first.

## Layout

- `docs/context.md`: decision framework, pattern catalog, comparison table, decision guide, examples index.
- `docs/adr/`: example Architecture Decision Records.
- `docs/diagrams/`: canonical diagram sources (`.mmd`, `.puml` with `house-style.puml`) and their PNGs.
- `docs/glossary.md`: every acronym used in any Markdown file in the repo.
- `examples/contracts/`: OpenAPI, Protobuf, AsyncAPI, CloudEvents and MCP tool examples.
- `examples/java-reliability/`: Java 25 + JDBC (H2) outbox, relay, idempotent consumer, retry with jitter and
  Standard Webhooks signature verification, with JUnit 5 tests.
- `docs/articles/<platform>/`: `article.md`, banner, `diagrams/`, `images/`. One angle and title per platform.
- `docs/presentations/`: Marp `slides.md`, PDF, editable PPTX, `GOOGLE_SLIDES.md`.

## Commands

```bash
make test       # mvn -B verify in examples/java-reliability
make diagrams   # render every .puml and .mmd to a PNG next to its source
make lint       # markdownlint-cli2
make links      # offline relative-link check (lychee)
make slides     # Marp PDF + editable PPTX
make check      # lint, links, test
```

CI: `.github/workflows/docs.yml` (markdownlint, link check) and `.github/workflows/ci.yml` (Maven build and tests).
Dependabot covers Maven and GitHub Actions. No deployment workflows.

## Conventions

- Code snippets in articles are copied verbatim from `examples/`; change the code here first, then every article.
- Shared diagrams have one canonical source in `docs/diagrams/`; article copies must stay byte-identical (`cmp`).
  InfoQ and JavaPro keep their own original diagrams.
- Prose: sentence-case headings, no em dashes, no fabricated numbers, no AI-assistance statements, never name the
  author's employer or internal tools. Keep examples domain-neutral (e-commerce, SaaS, IoT, media, logistics); do
  not narrow the focus to banking or any single industry.
- Update `docs/glossary.md` whenever a new acronym appears in any Markdown file.
- Author: Wallace Espindola, Solution Architect, <wallace.espindola@gmail.com>,
  <https://www.linkedin.com/in/wallaceespindola/>, <https://github.com/wallaceespindola/>

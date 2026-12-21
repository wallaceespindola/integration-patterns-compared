# Getting this deck into Google Slides

The deck is `integration-patterns-compared.pptx` (25 slides, 16:9, with speaker notes).

## Step 0: Get the file

- From a clone: `docs/presentations/integration-patterns-compared.pptx`.
- From GitHub without cloning: open [the file on GitHub](https://github.com/wallaceespindola/integration-patterns-compared/blob/main/docs/presentations/integration-patterns-compared.pptx) and click **Download raw file**.

## Option 1: Open it as a new Google Slides presentation

1. Go to [Google Slides](https://slides.google.com).
2. Click **Blank presentation**, then **File > Open** (or press Ctrl+O / Cmd+O).
3. Choose the **Upload** tab and drop `integration-patterns-compared.pptx` in.
4. When it opens, use **File > Save as Google Slides** so you edit a native copy, not the PPTX.

## Option 2: Add the slides to a deck you already have

1. Open your existing presentation in Google Slides.
2. Go to **File > Import slides**.
3. Choose the **Upload** tab and select `integration-patterns-compared.pptx`.
4. Pick **All** (or only the slides you want). Leave **Keep original theme** checked so the dark title slides and colors stay as designed.
5. Click **Import slides**. They're added after the slide you have selected.

## Option 3: Through Google Drive

1. Upload `integration-patterns-compared.pptx` to [Google Drive](https://drive.google.com) (**New > File upload**).
2. Right-click the file and choose **Open with > Google Slides**.
3. Use **File > Save as Google Slides** to convert it.

To have every PPTX convert automatically on upload, turn on **Drive settings > Convert uploads to Google Docs editor format**.

## After importing

- Speaker notes come along: **View > Show speaker notes**.
- The deck uses only Arial and Courier New, so fonts don't get substituted.
- Diagrams are PNG images, so they look the same as in PowerPoint.
- Check the table slides (5, 6, 10, 11 and 12) once; row heights can shift slightly.
- To present: **Slideshow** (top right), or **Presenter view** from its dropdown to see your notes.

## Keynote

Open `integration-patterns-compared.pptx` in Keynote (**File > Open**). The slides and speaker notes come through; check the table slides (5, 6, 10, 11 and 12) once.

## Speaker Deck

Speaker Deck takes PDF only. Sign in at [speakerdeck.com](https://speakerdeck.com), click **New Deck**, set visibility to **Only me** before choosing the file, upload `integration-patterns-compared.pdf`, fill in the fields below, then publish when ready. The PDF is exported from the Marp deck (`slides.md`) and has the same 25 slides.

- **Title:** Integration Patterns Compared: Choose by Interaction, Not by Protocol
- **Category:** Technology
- **Language:** English
- **Visibility:** Only me (switch to public after review)

**Description:**

```text
Most teams pick one integration protocol and use it for every interaction: REST everywhere, gRPC everywhere or Kafka everywhere. Each choice fits some interactions and hurts others. There is no best protocol, only the best fit for a given interaction, and a solution architect makes that call per interaction, from latency, coupling, consistency, direction and what the team can operate.

This talk classifies interactions into synchronous request/response, real-time push, asynchronous messaging, data integration and AI agent integration, then walks through the trade-offs, a decision flow, defaults by boundary and the reliability patterns that make any choice hold up in production, with contracts, an ADR and tested Java code from the repository.

What the talk covers:
- Classifying the interaction before naming a protocol
- Quality attributes and the six dimensions of coupling
- Sync vs async and how availability multiplies across call chains
- Queries, commands and events
- A decision flow, integration topologies and defaults by boundary
- Failure modes of synchronous and asynchronous integrations
- Transactional outbox, idempotent consumer and retry with jitter in Java
- Contracts with OpenAPI and AsyncAPI, and MCP tools for AI agents
- A reference architecture, anti-patterns and recording the decision in an ADR

Code and examples:
https://github.com/wallaceespindola/integration-patterns-compared

Speaker: Wallace Espindola, Solution Architect
Email: wallace.espindola@gmail.com
LinkedIn: https://www.linkedin.com/in/wallaceespindola/
GitHub: https://github.com/wallaceespindola/
More talks (Sessionize): https://sessionize.com/wallace-espindola/
All links: https://linktr.ee/wallace.espindola
Support my work: https://www.buymeacoffee.com/wallace.espindola
```

## Marp alternative (HTML / PDF)

`docs/presentations/slides.md` is a [Marp](https://marp.app) deck with speaker notes as HTML comments. Export it without PowerPoint:

```bash
# PDF (the Speaker Deck file) and the editable PPTX
make slides

# HTML
npx @marp-team/marp-cli docs/presentations/slides.md --allow-local-files -o docs/presentations/slides.html

# PPTX (Marp's own export, an alternative to the bundled one)
npx @marp-team/marp-cli docs/presentations/slides.md --pptx --allow-local-files -o docs/presentations/slides-marp.pptx
```

`--allow-local-files` lets Marp embed the diagram PNGs. If Marp cannot find a browser, point it at Chrome with `CHROME_PATH`.

## Diagrams

Sources live in `docs/presentations/diagrams/`, copied unchanged from the shared `docs/diagrams/`:

| Diagram | Source | Render |
| --- | --- | --- |
| Sync vs async availability | `sync-vs-async.mmd` | `mmdc -i sync-vs-async.mmd -o sync-vs-async.png -b white -s 2` |
| Decision flow | `decision-flow.mmd` | `mmdc -i decision-flow.mmd -o decision-flow.png -b white -s 2` |
| Outbox and idempotent consumer | `outbox-sequence.puml` (includes `house-style.puml`) | `plantuml -tpng outbox-sequence.puml` |
| Reference architecture | `reference-architecture.mmd` | `mmdc -i reference-architecture.mmd -o reference-architecture.png -b white -s 2` |

---

Author: Wallace Espindola, Solution Architect, <wallace.espindola@gmail.com>
LinkedIn: <https://www.linkedin.com/in/wallaceespindola/> | GitHub: <https://github.com/wallaceespindola/>
Repo: <https://github.com/wallaceespindola/integration-patterns-compared>

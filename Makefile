# Docs plus one Java example module: specs, articles, slides, diagrams and tested reliability patterns.
PUML := $(shell find docs -name '*.puml')
MMD  := $(shell find docs -name '*.mmd')
DECK := docs/presentations/slides.md
DECK_NAME := integration-patterns-compared

.PHONY: help test diagrams lint links slides check clean

help: ## Show targets
	@grep -E '^[a-z-]+:.*## ' $(MAKEFILE_LIST) | awk -F':.*## ' '{printf "  %-10s %s\n", $$1, $$2}'

test: ## Build and test the Java examples
	cd examples/java-reliability && mvn -B verify

diagrams: ## Render all PlantUML and Mermaid sources to PNG next to their source
	@for f in $(PUML); do plantuml -tpng "$$f"; done
	@for f in $(MMD); do npx -y @mermaid-js/mermaid-cli -i "$$f" -o "$${f%.mmd}.png" -b white -s 2; done

lint: ## Lint Markdown
	npx -y markdownlint-cli2 "**/*.md" "#node_modules" "#**/target"

links: ## Check relative links between Markdown files (offline)
	lychee --offline --no-progress --exclude-path examples/java-reliability/target "**/*.md"

slides: ## Export the Marp deck to PDF (Speaker Deck) and build the editable PPTX
	npx -y @marp-team/marp-cli $(DECK) --pdf --allow-local-files -o docs/presentations/$(DECK_NAME).pdf </dev/null
	uv run -q --with python-pptx --with pillow docs/presentations/build_pptx.py

check: lint links test ## Run all checks

clean: ## Remove build output and HTML exports
	rm -rf examples/java-reliability/target docs/presentations/*.html

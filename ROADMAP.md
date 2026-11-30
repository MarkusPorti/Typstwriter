# Roadmap

Architecture decisions:

| Area | Decision |
|---|---|
| Language support | Hybrid: Tinymist via the platform LSP API, plus an own lexer for instant highlighting |
| Target IDEs | 2025.2+ (platform LSP API, no LSP4IJ dependency) |
| Preview | Tinymist preview server embedded via JCEF; fallback: open in external browser |
| Tinymist binary | Downloaded on first start (checksum verified); custom path supported |

| Phase | Content |
|---|---|
| 0 – Setup | Repo, Gradle build, CI, license, vendor profile **(done, except Marketplace vendor profile)** |
| 1 – Language base | Tinymist lifecycle (locate / download / start / restart), completion, diagnostics, hover, go-to-definition, formatting, semantic tokens **(done; Tinymist update checks still open)** |
| 2 – Preview | Split editor (source / split / preview) based on JCEF **(done)** |
| 3 – Main file & scroll sync | Per-project main file setting, context action, editor-to-preview scroll and cursor sync, click-to-source **(done; see open points below)** |
| 4 – Export | Dialog for PDF, PNG, SVG: page range, PPI, PDF standard, target path **(done)** |
| 5 – Release 1.0 | Marketplace listing, docs, screenshots, tests across IDE versions |
| 6 – Later | Structure view, live templates, package management, snippets, spellcheck |

## Open points

- Scroll sync: the editor drives the preview; the preview does not drive the editor while scrolling (only clicks jump to the source).
- Preview does not follow the IDE's dark theme yet.
- Tinymist update checks.
- Renamed LSP API (2026.1.4+: `LspServerSupportProvider` → `LspIntegrationProvider`, `LspServer` → `LspClient`, `LspServerManager` → `LspClientManager`, `ProjectWideLspServerDescriptor` → `ProjectWideLspClientDescriptor`, `LspServerWidgetItem` → `LspClientWidgetItem`). Postponed on purpose: the new names do not exist in 2025.2, the old ones are only deprecated (not scheduled for removal as of 2026.2.3). Migrate when dropping 2025.x or when JetBrains schedules them for removal. The parts that were scheduled for removal are already migrated.

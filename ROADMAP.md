# Roadmap

## Architecture decisions

| Area | Decision |
|---|---|
| Language support | Hybrid: Tinymist via the platform LSP client API, plus an own lexer for instant highlighting (Tinymist's semantic tokens are not used) |
| Target IDEs | 2026.2+ (platform LSP client API, JCEF as bundled plugin); compiled against the oldest supported IDE, newer ones checked with the Plugin Verifier; no LSP4IJ dependency, no fallbacks for older IDEs |
| Preview | Tinymist's preview page embedded via JCEF, with styling and scroll behavior adjusted by injected scripts; fallback: open in an external browser |
| Export | `tinymist compile` run in the background |
| Tinymist binary | Downloaded on first use (checksum verified), daily update check; custom path and `PATH` supported |

## Phases

| Phase | Content | Status |
|---|---|---|
| 0 – Setup | Repo, Gradle build, CI, license | done |
| 1 – Language base | Tinymist lifecycle (locate / download / update / start / restart), completion, diagnostics, hover, go to definition, formatting, highlighting | done |
| 2 – Preview | Split editor (source / split / preview) based on JCEF, dark theme, partial rendering | done |
| 3 – Main file & scroll sync | Per-project main file, editor-to-preview scroll and cursor sync, click-to-source | done |
| 4 – Export | Dialog for PDF, PNG, SVG (page range, PPI, PDF standard, target path), PDF button | done |
| 5 – Release 0.2.0 | Documentation, Marketplace description and vendor, compatibility checks (2026.2 – 2026.3), example document | done |
| | Screenshots, Marketplace review of the initial upload (0.1.0), publishing 0.2.0 through the CI | open |
| 6 – Later | Structure view, live templates, package management, snippets, spellcheck | ideas |

## Not planned

- Scrolling the preview does not scroll the editor. The editor drives the preview, and clicking in the preview jumps to the source, which covers the common need. Syncing both directions risks the two views pushing each other around.

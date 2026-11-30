# Roadmap

Architecture decisions:

| Area | Decision |
|---|---|
| Language support | Hybrid: Tinymist via the platform LSP API, plus an own lexer for instant highlighting |
| Target IDEs | 2026.2+ (platform LSP client API, JCEF as bundled plugin; no LSP4IJ dependency, no fallbacks for older IDEs) |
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
- Tinymist update checks.

# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Tinymist update check: once a day the plugin looks for a newer Tinymist release on GitHub. Typstwriter's own copy is updated with one click. For a Tinymist installed on the system (custom path or `PATH`) it shows the installed version and how to update it, derived from where it is installed (Cargo, Homebrew, Scoop, WinGet, Nix, Mason, VS Code extension, system package manager), with *Copy command*; Tinymist from the `PATH` can also be replaced by Typstwriter's copy. Release notes and *Ignore this version* are offered as well. *Settings | Tools | Typstwriter* has a switch for it and *Check Now*; downloading the tested version there goes back from a newer one.
- Dark preview: with a dark IDE theme the preview inverts the colors of the pages (images keep their colors) and uses the editor background around them. The preview's scrollbars look like the IDE's. *Settings | Tools | Typstwriter | Preview | Theme* can also force light or dark. Switching the theme restarts the preview.
- Export to PDF, PNG and SVG (*Export Typst Document…* in the Tools menu and the editor, tab and project view context menus): page selection, resolution for PNG, PDF standard (PDF 1.4–2.0, PDF/A, PDF/UA; preselected from a default in the settings, PDF 2.0 unless changed), output path with page number templates for PNG/SVG, optionally opening the result. Runs `tinymist compile` in the background; errors and warnings are shown in a notification. The last choices are remembered per project.
- *PDF* and *Export…* in the editor's toolbar (the floating toolbar in the top right corner with the new UI, next to the layout switches): *PDF* exports the previewed document (the main file if set) straight to a PDF next to it (all pages, the default PDF standard from *Settings | Tools | Typstwriter*, PDF 2.0 unless changed); *Export…* opens the export dialog. *Export Typst Document to PDF* is also in the Tools menu.
- Much richer syntax highlighting: the lexer now follows markup, code and math mode. Headings, strong and emphasized text (bold/italic), term lists, function calls and declarations, parameters (named arguments, `let` parameters, closure parameters), fields, keywords, literals, strings, numbers with units, labels and references, links, list markers, shorthands and `#` expressions get their own colors; math is split into variables (italic), symbols, functions, named arguments, numbers and operators. Colors fall back to keys that are colored in all bundled schemes, and Tinymist's semantic tokens no longer paint over them.
- Color settings page under *Settings | Editor | Color Scheme | Typst* with a demo text.
- Opening or focusing another file brings the preview to the caret position in that file. Several candidate positions are sent (nearest last), so files that start with code or markup still scroll to the first text that is rendered.

### Fixed
- After a plugin update that ships a newer tested Tinymist version, the already downloaded Tinymist is still used (it was reported as missing before).
- Looking up `tinymist` on the `PATH` no longer uses a platform API that is scheduled for removal in IDE 2026.3.
- The area around the pages in the preview used a fixed gray; it now matches the editor background.
- Scroll synchronization: Tinymist only resolves positions inside rendered text, so scroll and caret positions are now nudged into the text (previously the editor position was never found).
- Switching between files of the same document no longer restarts the preview: one preview (and one browser) is shared per document and kept alive briefly after the last editor closes.
- Plugin Verifier failures on newer IDEs: no more use of internal LSP API, and no dependency on a Kotlin default-argument bridge that newer platforms lack.
- Removed usages of deprecated platform APIs where a replacement exists.
- Opening or closing tabs no longer logs "Already disposed" from the embedded browser: the preview is attached only after Swing finished adding the editor to the window.
- Tinymist's custom notifications no longer flood the IDE log with warnings.

### Changed
- **Requires IDE 2026.2 or newer** (was 2025.2). The plugin uses the renamed LSP client API (`LspIntegrationProvider`, `LspClient`, …) and depends on the bundled JCEF plugin that the preview browser moved into with 2026.2, without fallbacks for older IDEs. Verified with 2026.2, 2026.2.3, 2026.3.0.1 and 2026.3.1 RC (Plugin Verifier: compatible, no deprecated API; build and test suite on 2026.2 and 2026.3.0.1).
- Tinymist's semantic tokens are no longer requested at all (they were already ignored), which saves work after every change. Uses the LSP customization API instead of the per-feature descriptor property that is scheduled for removal.
- Replaced further APIs scheduled for removal in IDE 2026.2 (toolbar text of the export actions, document list in the export dialog). The Plugin Verifier now reports no scheduled-for-removal usages on 2026.2.3.
- Faster preview for long documents: Tinymist renders only the visible part (*Render only the visible part of the document* in the settings, on by default). In a 63-page document this cut the first rendering from about 2 s to 0.25 s, the DOM from 190,000 to 1,600 elements and the browser's blocking work per jump from 330 ms (up to 3 s) to under 175 ms.
- The embedded preview browser renders at 60 instead of 30 frames per second.
- The preview follows the editor while it is scrolling, not only once it stops: scroll sync is throttled (at most every 20 ms, also during continuous touchpad scrolling) instead of debounced, and the preview glides smoothly towards the latest position instead of restarting its scroll animation with every jump. Scrolling the preview by hand stops the animation.
- A started language server is picked up within 250 ms instead of 700 ms.
- CI no longer runs on `main`; it runs on `beta` and `release` and manually. Publishing is manual-only.

### Added
- Project skeleton: Gradle build, plugin descriptor, CI.
- `.typ` file type, baseline lexer and syntax highlighting, comment toggling.
- Tinymist language server integration through the platform LSP API (completion, diagnostics, hover, navigation, formatting, semantic tokens).
- Automatic, checksum-verified download of a pinned Tinymist release; custom executable path and `PATH` lookup.
- Split editor with live preview (editor only / split / preview only), rendered by Tinymist's preview server in an embedded browser. Clicking in the preview jumps to the source.
- Per-project main file: *Set as Typst Main File* in the project view, editor and tab context menus, stored in `.idea/typstwriter.xml`. The preview renders the main file and restarts when it changes.
- Scroll synchronization from the editor to the preview (off / follow cursor / follow cursor and scrolling).
- Settings page under *Settings | Tools | Typstwriter*.

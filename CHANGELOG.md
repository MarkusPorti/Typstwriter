# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and the project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.2.1] - 2026-12-01

### Fixed
- Typstwriter is now marked as incompatible with other Typst plugins (typst-renderer, Kvasir and Scribe Pro), so the IDE asks to disable one of them instead of failing with "Language with ID 'Typst' is already registered" when both are active.

## [0.2.0] - 2026-12-01

First full release. Requires an IntelliJ-based IDE 2026.2 or newer.

### Editing
- `.typ` file type with syntax highlighting that follows Typst's markup, code and math modes: headings, strong and emphasized text, list and term markers, raw text, labels, references, links, escapes and shorthands; keywords, function calls and declarations, parameters and named arguments, fields, strings, numbers with units and operators; math variables, symbols, functions and operators.
- Color settings page under *Settings | Editor | Color Scheme | Typst*, with colors that work in all bundled color schemes.
- Comment toggling.

### Language server
- Tinymist integration through the platform LSP API: code completion, diagnostics, hover, go to definition and formatting.

### Preview
- Split editor with live preview (editor only / split / preview only), rendered by Tinymist's preview in an embedded browser. Clicking in the preview jumps to the source.
- The preview follows the editor smoothly while moving the caret or scrolling, including continuous touchpad scrolling; opening or focusing a file brings the preview to its caret position.
- Dark preview for dark IDE themes (page colors inverted, images unchanged, editor background around the pages, IDE-style scrollbars); can be forced light or dark.
- Fast preview for long documents: only the visible part is rendered (can be turned off).
- One preview per document, shared by all editors of that document, so switching between chapters is instant.
- Per-project main file (*Set as Typst Main File* in the project view, editor and tab context menus, stored in `.idea/typstwriter.xml`). The preview and the export use it.

### Export
- *PDF* button in the editor toolbar: exports straight to a PDF next to the document.
- *Export…* dialog for PDF, PNG and SVG: page selection, PNG resolution, PDF standard (PDF 1.4–2.0, PDF/A, PDF/UA), output path with page number templates for PNG/SVG, optionally opening the result. The last choices are remembered per project. Also in the *Tools* menu and the editor, tab and project view context menus.
- Default PDF standard in the settings (PDF 2.0 unless changed).

### Tinymist management
- Automatic, checksum-verified download of the tested Tinymist release (0.15.12); alternatively a custom executable or `tinymist` from the `PATH`.
- Daily update check: Typstwriter's own copy is updated with one click. For a Tinymist installed on the system, the notification shows the installed version and how to update it (Cargo, Homebrew, Scoop, WinGet, Nix, Mason, VS Code extension, system package manager). Release notes and *Ignore this version* are offered as well.

### Settings
- *Settings | Tools | Typstwriter*: Tinymist executable, download of the tested version, update check with *Check Now*, preview theme, partial rendering, scroll synchronization (off / follow cursor / follow cursor and scrolling), default PDF standard.

## [0.1.0] - 2026-11-29

Initial upload to the JetBrains Marketplace, an early development state.

[Unreleased]: https://github.com/MarkusPorti/Typstwriter/compare/v0.2.1...HEAD
[0.2.1]: https://github.com/MarkusPorti/Typstwriter/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/MarkusPorti/Typstwriter/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/MarkusPorti/Typstwriter/releases/tag/v0.1.0

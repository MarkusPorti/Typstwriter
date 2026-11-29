# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Opening or focusing another file brings the preview to the caret position in that file. Several candidate positions are sent (nearest last), so files that start with code or markup still scroll to the first text that is rendered.

### Fixed
- Scroll synchronization: Tinymist only resolves positions inside rendered text, so scroll and caret positions are now nudged into the text (previously the editor position was never found).
- Switching between files of the same document no longer restarts the preview: one preview (and one browser) is shared per document and kept alive briefly after the last editor closes.
- Plugin Verifier failures on newer IDEs: no more use of internal LSP API, and no dependency on a Kotlin default-argument bridge that newer platforms lack.
- Removed usages of deprecated platform APIs where a replacement exists.
- Opening or closing tabs no longer logs "Already disposed" from the embedded browser: the preview is attached only after Swing finished adding the editor to the window.
- Tinymist's custom notifications no longer flood the IDE log with warnings.

### Changed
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

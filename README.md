# Typstwriter

An unofficial, open-source [Typst](https://typst.app) plugin for IntelliJ-based IDEs
(IntelliJ IDEA, PyCharm, and friends), built on top of the
[Tinymist](https://github.com/Myriad-Dreamin/tinymist) language server.

> **Status:** early development. Only the project skeleton and baseline syntax highlighting exist so far.

## Planned features

- [x] `.typ` file type and baseline syntax highlighting
- [ ] Code completion, diagnostics, hover and navigation via Tinymist (LSP)
- [ ] Preview: source only, split, or rendered only (like the Markdown plugin)
- [ ] Configurable main file per project
- [ ] Synchronized scrolling between source and preview
- [ ] PDF export dialog (page range, resolution, PDF standard, ...)

See [ROADMAP.md](ROADMAP.md) for details.

## Requirements

- An IntelliJ-based IDE, version **2025.2 or newer** (the plugin relies on the platform LSP API).
- Tinymist is downloaded automatically on first use (planned); you can also point the plugin to your own binary.

## Building from source

Requires JDK 21.

```sh
git clone git@github.com:MarkusPorti/Typstwriter.git
cd Typstwriter
./gradlew runIde        # start a sandbox IDE with the plugin
./gradlew check         # run tests
./gradlew buildPlugin   # build the distributable ZIP into build/distributions
./gradlew verifyPlugin  # run the JetBrains Plugin Verifier against recent IDEs
```

## Releasing

Pushing a tag like `v0.1.0` runs the release workflow, which publishes to the JetBrains Marketplace.
It needs these repository secrets: `PUBLISH_TOKEN`, `CERTIFICATE_CHAIN`, `PRIVATE_KEY`, `PRIVATE_KEY_PASSWORD`.
The very first version of a plugin has to be uploaded manually through the Marketplace web UI.

## License

[Apache License 2.0](LICENSE). Typstwriter is not affiliated with or endorsed by Typst GmbH.

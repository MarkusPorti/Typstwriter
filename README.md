# Typstwriter

[Typst](https://typst.app) support for IntelliJ IDEA, PyCharm and other JetBrains IDEs, built on the
[Tinymist](https://github.com/Myriad-Dreamin/tinymist) language server.

![Typst source and live preview side by side](docs/screenshots/split-preview-dark.png)

## Features

- Syntax highlighting, completion, diagnostics and formatting
- Live preview next to the editor that follows your cursor, with a dark mode
- Export to PDF, PNG and SVG
- Tinymist is downloaded and kept up to date for you

## Installation

Requires a JetBrains IDE 2026.2 or newer.

Install *Typstwriter* from *Settings | Plugins | Marketplace* and open a `.typ` file.
If Tinymist is not installed yet, the plugin offers to download it.

## Building from source

You need JDK 21.

```sh
git clone https://github.com/MarkusPorti/Typstwriter.git
cd Typstwriter
./gradlew runIde   # start an IDE with the plugin
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for development details.

## Contributing

Bug reports and pull requests are welcome in the
[issue tracker](https://github.com/MarkusPorti/Typstwriter/issues).

## License

[Apache License 2.0](LICENSE).
Typstwriter is not affiliated with or endorsed by Typst GmbH.

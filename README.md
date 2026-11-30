# Typstwriter

An unofficial, open-source [Typst](https://typst.app) plugin for IntelliJ-based IDEs
(IntelliJ IDEA, PyCharm, and friends), built on top of the
[Tinymist](https://github.com/Myriad-Dreamin/tinymist) language server.

> **Status:** early development. Highlighting, the Tinymist language server integration and the split-editor preview exist; only the export is still to come.

## Planned features

- [x] `.typ` file type and baseline syntax highlighting
- [x] Code completion, diagnostics, hover, navigation, formatting and semantic highlighting via Tinymist (LSP)
- [x] Preview: source only, split, or rendered only (like the Markdown plugin)
- [x] Configurable main file per project (context menu *Set as Typst Main File*, stored in `.idea/typstwriter.xml`)
- [x] Scroll synchronization from the editor to the preview (cursor and scrolling, configurable); clicking in the preview jumps to the source
- [ ] PDF export dialog (page range, resolution, PDF standard, ...)

See [ROADMAP.md](ROADMAP.md) for details.

## Requirements

- An IntelliJ-based IDE, version **2026.2 or newer** (the plugin relies on the platform LSP client API and the bundled JCEF browser).
- [Tinymist](https://github.com/Myriad-Dreamin/tinymist) as language server. When none is found, Typstwriter offers to download a pinned, checksum-verified release. You can also use `tinymist` from your `PATH` or choose an executable under *Settings | Tools | Typstwriter*.

## Development

### Setup

You need **JDK 21** and `JAVA_HOME` pointing to it. Gradle and the IDE dependencies are downloaded by the Gradle wrapper, so nothing else has to be installed.

Arch Linux / CachyOS (fish):

```fish
sudo pacman -S jdk21-openjdk
set -Ux JAVA_HOME /usr/lib/jvm/java-21-openjdk
```

Other Linux distributions, macOS and Windows: install a JDK 21 distribution (for example [Temurin](https://adoptium.net/)) and set `JAVA_HOME` to its directory.

Check the setup with `echo $JAVA_HOME` and `$JAVA_HOME/bin/java -version`.

### Getting the code

```sh
git clone git@github.com:MarkusPorti/Typstwriter.git
cd Typstwriter
```

### Common tasks

```sh
./gradlew runIde        # start a sandbox IDE (IntelliJ IDEA Ultimate 2026.2) with the plugin
./gradlew check         # run tests
./gradlew buildPlugin   # build the distributable ZIP into build/distributions
./gradlew verifyPlugin  # run the JetBrains Plugin Verifier against recent IDEs (downloads several GB)
./gradlew verifyPlugin -PverifierIde=/path/to/ide   # ... or against a locally installed IDE (fast)
```

The first `runIde` downloads the IDE (about 1 GB) and takes a few minutes. Later runs reuse the Gradle cache.

## Branches, CI and releases

| Branch | Purpose | CI |
|---|---|---|
| `main` | Development state | none (saves resources) |
| `beta` | Release candidates; used to test changes including a deployment | runs on every push |
| `release` | Released state | runs on every push |

Workflow: develop on `main`, merge into `beta` for a test run, and merge into `release` for the actual release.
The CI (`.github/workflows/ci.yml`) builds, runs the tests and the JetBrains Plugin Verifier. It can also be started manually for any branch from the *Actions* tab.

Publishing to the JetBrains Marketplace is never automatic. Start the CI manually on `beta` or `release` and tick *publish*.
The version in `gradle.properties` decides the channel: a pre-release suffix such as `0.2.0-beta.1` goes to the `beta` channel, anything else to `default`.
The repository needs these secrets: `PUBLISH_TOKEN`, `CERTIFICATE_CHAIN`, `PRIVATE_KEY`, `PRIVATE_KEY_PASSWORD`.
The very first version of a plugin has to be uploaded manually through the Marketplace web UI.

## License

[Apache License 2.0](LICENSE). Typstwriter is not affiliated with or endorsed by Typst GmbH.

# Contributing

## Setup

You need **JDK 21** with `JAVA_HOME` pointing to it. Gradle and the IDE are downloaded by the Gradle wrapper.

```sh
./gradlew runIde        # start a sandbox IDE with the plugin (first run downloads the IDE)
./gradlew check         # run the tests
./gradlew buildPlugin   # build the plugin ZIP into build/distributions
./gradlew verifyPlugin  # run the JetBrains Plugin Verifier
```

The plugin is compiled against the oldest supported IDE (`platformVersion` in `gradle.properties`).
To check newer IDEs locally:

```sh
./gradlew verifyPlugin -PverifierIde=/path/to/ide
./gradlew test -PlocalPlatform=/path/to/ide
```

`examples/showcase` is a small multi-file document that uses most of Typst's syntax. Open it in the
sandbox IDE (set `main.typ` as main file) to try highlighting, the preview and the export, or to take
screenshots. The lexer tests also run over it.

If `DISPLAY` is set but no X server is reachable, run the tests with `env -u DISPLAY ./gradlew test`.

## Branches and releases

| Branch | Purpose |
|---|---|
| `main` | Development |
| `beta` | Release candidates |
| `release` | Released state |

CI builds, tests and verifies the plugin on every push to `beta` and `release`, and can be started manually.
Publishing to the JetBrains Marketplace is manual: start the CI on `beta` or `release` and tick *publish*.
A pre-release version such as `0.2.0-beta.1` goes to the beta channel, anything else to the default channel.
The repository needs the secrets `PUBLISH_TOKEN`, `CERTIFICATE_CHAIN`, `PRIVATE_KEY` and `PRIVATE_KEY_PASSWORD`.

See [ROADMAP.md](ROADMAP.md) for plans and [CHANGELOG.md](CHANGELOG.md) for what changed.

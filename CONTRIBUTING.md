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

`main` is the stable state. Develop on `dev` (or a feature branch) and merge into `main`.
CI builds, tests and verifies the plugin on every push and pull request to `main`.

To release a version:

1. Set `pluginVersion` in `gradle.properties` and give its `CHANGELOG.md` section a date
   (`## [0.3.0] - 2027-01-15`), then merge into `main`.
2. Tag the commit on `main` and push the tag:

   ```sh
   git tag v0.3.0
   git push origin v0.3.0
   ```

The release workflow then checks the tag against the version and the CHANGELOG, runs the CI,
publishes the plugin to the JetBrains Marketplace and creates a GitHub release with the CHANGELOG
section and the plugin ZIP. A pre-release version such as `0.3.0-beta.1` goes to the Marketplace
beta channel and becomes a GitHub pre-release.

The repository needs the secrets `PUBLISH_TOKEN`, `CERTIFICATE_CHAIN`, `PRIVATE_KEY` and `PRIVATE_KEY_PASSWORD`.

See [ROADMAP.md](ROADMAP.md) for plans and [CHANGELOG.md](CHANGELOG.md) for what changed.

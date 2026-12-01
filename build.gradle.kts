import org.jetbrains.changelog.Changelog
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
    id("org.jetbrains.changelog")
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation("junit:junit:4.13.2")

    intellijPlatform {
        // `-PlocalPlatform=/path/to/ide` builds and tests against a local IDE installation instead,
        // e.g. to check a newer IDE than `platformVersion` before supporting it.
        val localPlatform = providers.gradleProperty("localPlatform").orNull?.takeIf { it.isNotBlank() }
        if (localPlatform != null) {
            local(localPlatform)
        } else {
            intellijIdeaUltimate(providers.gradleProperty("platformVersion"))
        }
        // The embedded browser of the preview (JCEF) is a bundled plugin since 2026.2.
        bundledPlugin("com.intellij.modules.jcef")
        testFramework(TestFrameworkType.Platform)
        pluginVerifier()
        zipSigner()
    }
}

intellijPlatform {
    pluginConfiguration {
        name = providers.gradleProperty("pluginName")
        version = providers.gradleProperty("pluginVersion")
        // "What's New" on the Marketplace: the CHANGELOG.md section of this version.
        val changelog = project.changelog // a local value, so the configuration cache can store the task
        changeNotes = providers.gradleProperty("pluginVersion").map { pluginVersion ->
            with(changelog) {
                renderItem(
                    (getOrNull(pluginVersion) ?: getUnreleased()).withHeader(false).withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            // No upper bound: the Plugin Verifier checks newer IDEs in CI instead.
            untilBuild = provider { null }
        }
    }

    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
        // Pre-release versions (e.g. 0.1.0-beta.1) go to the "beta" channel, everything else to "default".
        channels = providers.gradleProperty("pluginVersion").map {
            listOf(it.substringAfter('-', "").substringBefore('.').ifEmpty { "default" })
        }
    }

    pluginVerification {
        ides {
            // `-PverifierIde=/path/to/ide[,/path/to/other]` verifies against local installations,
            // which is much faster than downloading the recommended IDEs.
            val localIdes = providers.gradleProperty("verifierIde").orNull?.split(',')?.filter { it.isNotBlank() }
            if (localIdes.isNullOrEmpty()) {
                recommended()
            } else {
                localIdes.forEach { local(file(it.trim())) }
            }
        }
    }
}

changelog {
    // CHANGELOG.md is written by hand; do not require the default Added/Changed/... groups.
    groups.empty()
    repositoryUrl = providers.gradleProperty("pluginRepositoryUrl")
}

tasks {
    wrapper {
        gradleVersion = "9.9.3"
    }
}

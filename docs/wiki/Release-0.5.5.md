# Qavlen 0.5.5 release checklist

This checklist is for publishing the complete 0.5.5 release. The GitHub Actions release workflow runs only after a `v0.5.5` tag is pushed.

## Verify the release candidate

Keep `qavlenVersion=0.5.5-SNAPSHOT` while updating the ABI files. From the repository root, run:

```shell
./gradlew updateKotlinAbi --no-configuration-cache
./gradlew checkKotlinAbi --no-configuration-cache
./gradlew build --no-configuration-cache
./gradlew publishToMavenLocal -x test --no-configuration-cache
git diff --check
git diff --exit-code -- ':(glob)**/api/*.api'
```

Review and commit any ABI files changed by `updateKotlinAbi`; the final `git diff --exit-code` should then pass. The complete build runs compilation, unit and TestKit tests, formatting, static analysis, and ABI compatibility checks. `publishToMavenLocal` checks that all configured library and BOM publications can be assembled.

## Prepare and push 0.5.5

After the checks pass:

1. Change `qavlenVersion` in `gradle.properties` to `0.5.5`.
2. Change the changelog heading to `## 0.5.5 - YYYY-MM-DD`, remove the unreleased wording, and record only checks that actually passed. Update the compatibility table to distinguish CI results from server tests that were not run.
3. Run `./gradlew build --no-configuration-cache` and `./gradlew publishToMavenLocal -x test --no-configuration-cache` once more against the release version.
4. Commit and push the verified tree to `master`; confirm the CI workflow passes before tagging.
5. Add the repository Actions secrets `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET` for the Gradle Plugin Portal publisher.
6. Create and push the release tag:

```shell
git tag -a v0.5.5 -m "Release Qavlen 0.5.5"
git push origin v0.5.5
```

The release workflow verifies the version and changelog, builds and tests the tagged commit, publishes the plugin marker to the Gradle Plugin Portal, waits for 19 JitPack library JARs and the BOM POM, and creates the GitHub Release from the 0.5.5 changelog section.

## Confirm publication

Wait for the tag's **Release checks** action to finish successfully. Confirm `de.quadrixyt.qavlen` version `0.5.5` is visible in the [Gradle Plugin Portal](https://plugins.gradle.org/plugin/de.quadrixyt.qavlen), and check that JitPack serves the 19 `qavlen-*` module artifacts plus `qavlen-bom-0.5.5.pom`. Check the generated GitHub Release notes. If this is the first publication for the plugin publisher, complete any publisher verification requested by the Gradle Plugin Portal and rerun the release workflow after resolving it.

## Install the public plugin

The plugin comes from the Gradle Plugin Portal; its library dependencies and BOM come from JitPack. For projects that centralize repositories in `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://jitpack.io")
    }
}
```

Then apply the plugin and choose only the Qavlen modules the application uses:

```kotlin
plugins {
    id("java")
    id("de.quadrixyt.qavlen") version "0.5.5"
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable")
}

qavlen {
    version.set("0.5.5")
    platform("paper") // paper, velocity, minestom, jda or standalone
    modules {
        core()
        commands()
        game() // game-api plus the Paper adapter for this platform
    }
    processors {
        commandsJavac() // use commandsKsp() in a Kotlin project with KSP applied
    }
}
```

Declare the platform API separately (`compileOnly` for Paper/Velocity plugins and `implementation` for a standalone Minestom server). The plugin manages Qavlen versions with its BOM; it does not add server APIs or alter the consumer's Java toolchain. See [Gradle Plugin](Gradle-Plugin) for Kotlin and Groovy DSLs, metadata generation, Shadow relocations, development tasks, and dependency scopes.

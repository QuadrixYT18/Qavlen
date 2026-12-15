# Qavlen documentation

Qavlen provides optional Kotlin and Java libraries for JVM applications. Platform integrations are separate modules, so general-purpose modules do not add Paper, Velocity, Minestom or JDA dependencies.

## Start here

- [Paper quickstart](Paper-Quickstart.md) builds and installs a Paper plugin from scratch.
- [Getting Started](Getting-Started.md) runs a standalone configuration example.
- [Install with the Gradle plugin](Installation.md#install-with-the-gradle-plugin) is the recommended setup. Manual JitPack and Maven instructions are available on the same page.
- [Gradle Plugin](Gradle-Plugin.md) lists selectors, dependency scopes, and tasks.

## Modules

- [Core](Core.md) — shared JVM utilities
- [Configuration](Configuration.md) — path-based YAML/JSON and typed configuration
- [Serialization](Serialization.md) and [Language and Localization](Language-and-Localization.md)
- [Commands](Commands.md), [annotations](Annotations.md) and [Brigadier](Brigadier.md)
- [Storage](Storage.md), [caching](Cache.md) and [Redis](Redis.md)
- [Networking](Networking.md), [scheduling](Scheduler.md) and [update checks](Update-Checker.md)
- [Adventure](Adventure.md) — MiniMessage components

## Platforms

- [Paper and Folia](Paper.md), [Velocity](Velocity.md) and [JDA](JDA.md)
- [Game Framework](Game-Framework.md) with Paper and Minestom adapters
- [Inventory and Menus](Inventory-and-Menus.md) with Paper/Folia and Minestom adapters

## Reference

[Examples](Examples.md) · [Gradle Plugin](Gradle-Plugin.md) · [Java Usage](Java-Usage.md) · [Kotlin Usage](Kotlin-Usage.md) · [Compatibility](Compatibility.md) · [Troubleshooting](Troubleshooting.md) · [Migration Guides](Migration-Guides.md)

The repository's `docs/wiki/` directory is the source for this GitHub Wiki. The [wiki workflow](https://github.com/QuadrixYT18/Qavlen/blob/master/.github/workflows/wiki.yml) syncs it after changes land on `master`, if the wiki repository has been initialized.
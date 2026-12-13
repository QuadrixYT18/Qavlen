# Qavlen documentation

Qavlen provides optional Kotlin and Java libraries for JVM applications. Platform integrations are separate modules, so general-purpose modules do not add Paper, Velocity, Minestom or JDA dependencies.

## Start here

1. [Getting Started](Getting-Started) sets up a small project.
2. [Installation](Installation) explains repositories, coordinates and platform APIs.
3. Choose a [module](#modules) or [platform integration](#platforms) for the next step.

## Modules

- [Core](Core) — shared JVM utilities
- [Configuration](Configuration) — path-based YAML/JSON and typed configuration
- [Serialization](Serialization) and [Language and Localization](Language-and-Localization)
- [Commands](Commands), [annotations](Annotations) and [Brigadier](Brigadier)
- [Storage](Storage), [caching](Cache) and [Redis](Redis)
- [Networking](Networking), [scheduling](Scheduler) and [update checks](Update-Checker)
- [Adventure](Adventure) — MiniMessage components

## Platforms

- [Paper and Folia](Paper), [Velocity](Velocity) and [JDA](JDA)
- [Game Framework](Game-Framework) with Paper and Minestom adapters
- [Inventory and Menus](Inventory-and-Menus) with Paper/Folia and Minestom adapters

## Reference

[Examples](Examples) · [Gradle Plugin](Gradle-Plugin) · [Java Usage](Java-Usage) · [Kotlin Usage](Kotlin-Usage) · [Compatibility](Compatibility) · [Troubleshooting](Troubleshooting) · [Migration Guides](Migration-Guides)

The repository's `docs/wiki/` directory is the source for this GitHub Wiki. The [wiki workflow](https://github.com/QuadrixYT18/Qavlen/blob/master/.github/workflows/wiki.yml) syncs it after changes land on `master`, if the wiki repository has been initialized.
# Qavlen documentation

Qavlen provides optional Kotlin and Java libraries for JVM applications. Platform integrations are separate modules, so using a general-purpose module does not add Paper, Velocity, Minestom or JDA dependencies.

## Start here

1. [Getting Started](Getting-Started) introduces a small project.
2. [Installation](Installation) explains repositories, coordinates and platform APIs.
3. Choose a [module](#modules) or [platform integration](#platforms) for the next step.

## Modules

- [Core](Core) — resource handling and shared utilities
- [Configuration](Configuration), [typed configuration](Typed-Configuration) and [serialization](Serialization)
- [Language and Localization](Language-and-Localization)
- [Commands](Commands), [annotations](Annotations) and [Brigadier](Brigadier)
- [Storage](Storage), [caching](Cache) and [Redis](Redis)
- [Networking](Networking), [scheduling](Scheduler) and [update checks](Update-Checker)
- [Adventure](Adventure) — MiniMessage components
- [Inventory and Menus](Inventory-and-Menus) - unified Paper/Folia and Minestom menu API

## Platforms

- [Paper](Paper) and [Velocity](Velocity) server integrations
- [JDA](JDA) Discord integration
- [Game Framework](Game-Framework) with Paper and Minestom adapters

## Reference

[Examples](Examples) · [Gradle Plugin](Gradle-Plugin) · [Java Usage](Java-Usage) · [Kotlin Usage](Kotlin-Usage) · [Compatibility](Compatibility) · [Troubleshooting](Troubleshooting) · [Migration Guides](Migration-Guides)

The repository's `docs/wiki/` directory is the source for this GitHub Wiki. The [wiki workflow](https://github.com/QuadrixYT18/Qavlen/blob/master/.github/workflows/wiki.yml) syncs it after changes land on `master` when the repository wiki has been initialized.

# Migration Guides

This page collects migration notes for changes that affect existing Qavlen projects. Keep the existing `de.quadrixyt.qavlen` package names when updating library modules.

## Removed `qavlen-adventure`

The `qavlen-adventure` artifact was removed in 0.4.1. Use `qavlen-language` for `AdventureMessages`, or `qavlen-config` for `MessageComponents` and `PlaceholderFormatter`. See [Adventure and MiniMessage](Adventure#migrating-from-qavlen-adventure).

## Database migration behavior

`storage` supports SQLite, MariaDB and PostgreSQL. Cross-database migration is deliberately restricted and rejects schemas with unsupported indexes, foreign keys, or auto-increment behavior before writing. See [Storage](Storage#switching-databases).

## Inventory menus in 0.5.6

The old Paper-only `Menu`, `PaginatedMenu`, `MenuClick`, `ClickHandler`, and `Menus.install` API has been replaced by the unified menu modules. Add `modules { menu() }` to the Qavlen plugin configuration and create one platform adapter (`PaperMenus` or `MinestomMenus`) per application. Define menus with `menu<Player, ItemStack>(...)` in Kotlin or `MenusApi.builder(...)` in Java, then pass the resulting `MenuSpec` to the adapter's `open` method. See [Inventory and Menus](Inventory-and-Menus) for complete examples.

## Configuration factories in 0.5.7

`YamlConfig.load(File)` and `JsonConfig.load(File)` were convenience wrappers around the `Path` overloads and have been removed from the snapshot API. Convert a Java `File` with `file.toPath()`. The format-neutral `ConfigFile.load(Path)` factory now selects YAML or JSON from `.yml`, `.yaml` or `.json`, so callers that do not need a concrete config type can use one entry point.

```java
ConfigFile config = ConfigFile.load(file.toPath());
```

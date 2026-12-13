# Migration Guides

This page collects migration notes for changes that affect existing Qavlen projects. Keep the existing `de.quadrixyt.qavlen` package names when updating library modules.

## Menu sessions in 0.5.8

The 0.5.8 menu API adds direct navigation and closing to `MenuSession`, plus a Kotlin slot DSL. Existing adapter-based definitions remain valid. Replace runtime-level navigation where convenient:

```kotlin
// Before
runtime.push(player, child)
runtime.back(player)
runtime.close(player)

// After
click.session.open(child)
click.session.back()
click.session.close()
```

Use `PaperMenus.menu(...)` or `MinestomMenus.menu(...)` in Kotlin to let the platform factory infer player and item types. Java can continue to use `MenusApi.builder(...)`; click callbacks can now navigate with `click.getSession()`.

If your application implements `MenuSession` itself, implement the new `open(MenuSpec)`, `back()`, and `close()` methods. Applications using Qavlen's adapters do not need a custom implementation. See [Menus](Inventory-and-Menus) for the updated examples and currently supported capabilities.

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

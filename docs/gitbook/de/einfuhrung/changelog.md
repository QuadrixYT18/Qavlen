---
icon: clock-rotate-left
---

# Changelog

Alle Releases von Qavlen, das neueste zuerst. Diese Seite wird aus der Datei `CHANGELOG.md` im Repository erzeugt. Die Einträge sind auf Englisch.

## 0.7.0 - 2026-12-28

- Add `qavlen-minestom`, the Minestom platform module, with command support. `MinestomCommands` registers Qavlen commands (with aliases and subcommands) in Minestom's `CommandManager`, and `MinestomIntegration.install(...)` discovers `@Command` classes. Minestom receives the full typed structure, numbers with their range, booleans, words and free text, so clients show colours, usage hints and suggestions like on Paper and Velocity. Execution still goes through the shared dispatcher, so parsing, permissions, cooldowns and translated messages are identical on every platform. `@players` and the `MinestomPlayerArgument` argument type are included.
- Add `MinestomPermissions` because Minestom has no permission system. The default is `CONSOLE_ONLY`; `ALLOW_ALL` is for development. `FilePermissions` reads groups, inheritance, wildcards (`*`, `prefix.*`) and denials (`-node`) from a YAML file that it creates with an example, assigns players by UUID or name, and reloads on request without losing the previous permissions when the file is broken.
- Add named tab completions to the command framework. An argument can name `@players`, `@range:1-10`, `@booleans`, `@nothing` or a fixed list such as `red|green|blue`, with `Builder.completion(...)` or the new `@Completion` annotation (javac and KSP). Paper adds `@players` and `@worlds`, Velocity `@players` and `@servers`, Minestom `@players`, and `dispatcher.completions` registers your own. Unknown references are rejected when the command is registered. Brigadier trees and JDA autocomplete honour completions.
- Add `StandaloneUpdates` and `UpdateLauncher` to the updater for applications that run from their own JAR, such as Minestom servers and Discord bots. The workflow stages a newer release of the same application (same `Main-Class`, newer version). The bundled launcher installs it before the next start, restarts the application on exit code 75, starts the previous version when an update cannot be installed, and stops after five restarts within seconds.
- The Gradle plugin now applies Shadow for `platform("minestom")` and sets the jar's `Main-Class` from `application.mainClass` or `qavlen.minestomMainClass`. Minestom projects also get automatic command discovery, like Paper, Velocity and JDA. Opt out with `qavlen.autoShadow=false` or `automaticDiscovery.set(false)`. The new `qavlenLauncherJars` task copies the launcher libraries into `qavlen.launcherDirectory` (`build/qavlen/launcher`).
- Public API changes are additive. `CommandArgument` gained an optional `completion` property (the old constructor still exists) and the dispatcher a `suggestions(CommandArgument, ...)` overload. Platform projects now have their own Gradle group so that `platform:minestom` and `game:minestom` can share one classpath; the published Maven coordinates are unchanged.
- Add a changelog page to the GitBook in English and German, generated from this file by `scripts/sync_changelog.py`. Add Minestom command examples, a self-updating Minestom server (`examples/consumer/minestom-updater`), a quick start and a troubleshooting table to the documentation.
- Remove the GitHub wiki sources and sync. The guides live in GitBook only. Add a CI check that the scripts used by JitPack run on its old Python, which would have caught the failure of 0.6.4.

## 0.6.5 - 2026-12-16

- Fix the JitPack build. The module layout check could not run on JitPack's old Python and aborted the build of `v0.6.4` with a `SyntaxError`, so no 0.6.4 modules were published on JitPack. `jitpack.yml` no longer runs the check (CI and the release workflow still do), and the script is compatible with old Python versions again.
- Version 0.6.4 exists only as a Git tag and GitHub release. Use 0.6.5, which contains the same changes (Paper arena cloning fix and the GitBook documentation).

## 0.6.4 - 2026-12-16

- Fix arena cloning and reset on Paper 26. Paper loads custom worlds from `<level>/dimensions/<namespace>/<key>`, so a template copied to the world container without `level.dat` was ignored and an empty world was loaded without an error. Dimension templates are now copied to the dimension folder, legacy templates with `level.dat` are left for Paper to import, and a clone that Paper did not load from the copy now fails with an error.
- Move the user documentation to GitBook in German and English: a setup guide with and without the Gradle plugin (Gradle Kotlin DSL, Gradle Groovy DSL and Maven), one page per module with Java and Kotlin examples, and a guide for `PaperUpdates` (automatic update staging on Paper and Folia).
- Shorten `README.md` and `README.en.md` to a short description, the module list and a link to the documentation. The GitBook sources live in `docs/gitbook`.

## 0.6.3 - 2026-12-16

- Paper, Folia und Velocity erhalten automatisch lokale Run-Tasks mit geprüftem Serverdownload. `autoRun.set(false)` deaktiviert sie.
- Shadow wird für Velocity automatisch eingerichtet. KSP wird im passenden Projekt-Classpath bereitgestellt.

- Paper lädt vorhandene Sprachdateien automatisch und wählt die Spielersprache beim Rendern.
- Optionale PlaceholderAPI-Erweiterungen funktionieren in Nachrichten, Menütiteln und Item-Texten.
- Paper-Menüs unterstützen spielerspezifische Übersetzungsschlüssel über Kotlin-DSL und Java-Builder.
- Der Gradle-Task `qavlenScanTranslations` ergänzt erkannte Kotlin-Schlüssel mit leeren Werten.
- Mit `qavlen { jarFileName.set("MyPlugin.jar") }` lässt sich der Name des Shadow-JARs festlegen.
- `PaperUpdates.stageLocal` stellt ein geprüftes lokales JAR für den nächsten Serverstart bereit.
- README und Wiki sind auf Deutsch und Englisch verfügbar. Die Wiki-Navigation ist kompakter.
- Select JDBC drivers with `modules { storage("postgresql") }`; `storage()` defaults to MariaDB.
- Discover Kotlin or Java `CommandModule` implementations and register their definitions automatically.
- Add plain-text menu titles and Kotlin button callbacks on Paper and Minestom.
- Manage `PaperMenus` automatically through the optional menu adapter's service integration.
- Add native Paper, Velocity and JDA APIs to `compileOnly` automatically using the dependency catalog versions.
- Allow overriding or disabling platform API management in the Gradle DSL.
- Apply explicit Paper service bindings before discovery and close services if startup fails.
- Discover commands, services and native listeners through generated indexes for Paper, Velocity and JDA.
- Add typed constructor injection, service lifecycle management and optional Kotlin receiver DSLs.
- Enable discovery by default when selecting a supported platform.
- Configure command processing when selecting commands in Gradle; Kotlin requires the KSP Gradle plugin.
- Allow selecting the Paper API version with the platform and enable metadata generation.

## 0.6.2 - 2026-12-15

- Make the module layout check compatible with the Python version used by JitPack.
- Detect JitPack build failures immediately during release verification.
- Update installation examples and consumer defaults to 0.6.2.

## 0.6.1 - 2026-12-15

- Move the 20 library projects under `modules/` and group related implementations by feature.
- Keep Gradle project paths, artifact coordinates, APIs and the plugin DSL unchanged.
- Validate the module layout in CI, JitPack and release checks.
- Fix documentation links in both repository Markdown and the GitHub Wiki, and highlight Gradle plugin installation.

## 0.6.0 - 2026-12-15

- Publish 20 libraries. Core includes the scheduler, Config includes serialization and localization, Commands includes Brigadier, Menu combines the shared API and runtime, and Updater includes Paper staging.
- Use the Qavlen Gradle plugin in settings to configure dependency repositories, including restricted repository modes, and in the project to select modules and command processing.
- Configure Shadow and JAR verification through task providers. Build against Java 25 with Kotlin or Java.
- Config paths and typed JSON now share Jackson. Use resource factories on `SQLiteDatabase` and `MongoStorage`.
- See the migration guide (removed wiki page) for updated module coordinates.

## 0.5.9 - 2026-12-13

### Added

- Added the optional `qavlen-storage-sqlite` module with serialized file or in-memory access, prepared statements, async operations, migrations, savepoints, WAL checkpointing, snapshots and restore.
- Added the optional `qavlen-storage-mongodb` module with the official MongoDB Java driver, typed collections, query and update helpers, transactions, migrations, change streams, and GridFS.
- Added an opt-in updater workflow with artifact downloads, validation, staging, backup, lifecycle events, and persisted installation state. Check-only integrations continue to use `UpdateChecker`.
- Added `qavlen-updater-paper` for Paper/Folia's native restart update folder. Other JVM platforms can install a staged artifact from a separate launcher process after shutdown.
- Added optional module selectors to the Gradle plugin, BOM constraints, storage examples for Java and Kotlin, and Paper updater demos.

### Deployment

- MongoDB transactions and change streams require a replica set or sharded deployment.
- The SQLite driver requires a native library for the target OS and architecture when packaging a shaded distribution.
- Automatic update downloads and staging are opt-in. Paper applies staged updates on a regular server start.

## 0.5.8 - 2026-12-13

Qavlen 0.5.8 expands the menu framework with session navigation, native inventory views, reusable controls, and asynchronous pagination for Paper/Folia and Minestom.

### Added

- Added `PaperMenus.menu` and `MinestomMenus.menu` Kotlin factories so platform callers do not need to specify player and item generic types.
- Added the Kotlin slot DSL with static or asynchronous item providers, per-viewer enablement, and synchronous or asynchronous click actions.
- Added `MenuLayout.fromPattern` with validated content, decoration, and unavailable slots.
- Added per-session `open`, `back`, and `close` operations and rerendering when session values or page state change.
- Added a session-backed boolean toggle helper and explicit adapter capability sets.
- Added managed chest and hopper menus, platform-native inventory views, and Paper-native anvil input and confirmation dialogs.
- Added asynchronous and server-side pagination with search, filters, sorting and cancellation, plus slot animations and expanded click context.
- Added a Java usage test for pattern layouts and navigation from a click context.

### Changed

- Paper chest menus now use the Paper 26.3 `MenuType.Typed` and `InventoryViewBuilder` API. Rendered items are copied and unchanged slots are not written again.
- Minestom disconnect handling now removes the player's inventory and session associations.
- The 0.5.8 menu guide now describes the actual supported platform capabilities and limitations.

### Breaking changes and migration

The menu adapter API remains usable as in 0.5.7. A third-party implementation of the public `MenuSession` interface must implement `open(MenuSpec)`, `back()`, and `close()`. Applications that use Qavlen's Paper or Minestom adapters do not need to implement this interface.

Navigation can be kept on the session instead of calling the runtime directly:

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

```java
click.getSession().open(child);
click.getSession().back();
click.getSession().close();
```

## 0.5.7 - 2026-12-13
Qavlen 0.5.7 simplifies common configuration and cache operations and reduces work performed by first-row database queries. This release also removes redundant configuration factories. Those removals are source and binary breaking changes for callers of the affected `File` overloads; migration examples are included below.

## Changes

- Added `ConfigFile.load(Path)` as a format-neutral entry point. It detects YAML (`.yml`, `.yaml`) and JSON (`.json`) from the file name. Existing concrete `YamlConfig` and `JsonConfig` APIs remain available.
- Added explicit `ConfigFile.parse(text, format)` and `ConfigFile.read(input, format)` entry points for content without a file extension. This keeps format selection explicit for strings and streams and provides Java-callable static factories.
- Removed `YamlConfig.load(File)` and `JsonConfig.load(File)` convenience overloads. Use `Path` in Kotlin or `file.toPath()` in Java.
- Improved asynchronous cache behavior: concurrent requests share a load, a caller can cancel its own future without cancelling another caller's shared work, and failed or nullable loads do not poison later requests. Redis cache results follow the same waiter-cancellation behavior.
- Changed JDBC `queryFirst` to map only the first matching row rather than mapping all rows before returning one.
- Consolidated path-based and typed configuration guidance and updated the migration guide.

## Breaking changes and migration

The removed `File` overloads are the only configuration API removals in this release. They were convenience overloads; the `Path` overloads and concrete YAML/JSON APIs remain. Update Kotlin callers as follows:

```kotlin
// Before
val config = YamlConfig.load(file)

// After: select a concrete format
val config = YamlConfig.load(file.toPath())

// Or infer YAML/JSON from the file extension
val config = ConfigFile.load(file.toPath())
```

Java callers should use `Path` as well:

```java
// Before
YamlConfig config = YamlConfig.load(file);

// After
YamlConfig config = YamlConfig.load(file.toPath());

// Or use the format-neutral entry point
ConfigFile config = ConfigFile.load(file.toPath());
```

When parsing a string or stream without a file name, specify its format:

```kotlin
val yaml = ConfigFile.parse(text, ConfigFormat.YAML)
val json = ConfigFile.read(input, ConfigFormat.JSON)
```

```java
ConfigFile yaml = ConfigFile.parse(text, ConfigFormat.YAML);
ConfigFile json = ConfigFile.read(input, ConfigFormat.JSON);
```

The release does not merge library modules or remove library dependencies. The Gradle plugin version is `0.5.7`; JitPack library coordinates use the Git tag version `v0.5.7`.

## Verification

The local release candidate passed a clean Gradle 9.9.1 build without the build cache: 551 tasks completed successfully, including KtLint, Detekt, `checkKotlinAbi`, module tests, Java API tests, and all 17 Gradle Plugin TestKit tests. Across the repository test reports, 291 tests had no failures or errors; four environment-dependent tests were assumption-skipped: two Redis integration tests because `REDIS_URL` was not configured, and two filesystem tests because the Windows environment did not support the required POSIX permissions or symbolic-link operation.

`publishToMavenLocal` succeeded into an isolated repository. The release BOM POM and Gradle Module Metadata contain 23 constraints using `v0.5.7`; the repository contains 23 library module publications, and the Gradle plugin marker points to implementation version `0.5.7`. The independent manual, plugin, Paper/Folia, and Minestom consumer projects built against that isolated repository without Maven Local. Local Markdown links and `git diff --check` also passed. Public workflow results and availability are checked separately for the tagged release.
## 0.5.6 - 2026-12-12

### Added

- `menu-api` and `menu-core` provide platform-neutral menu definitions, per-player sessions, state, layouts, templates, pagination, asynchronous item providers, refresh, navigation, confirmation actions and text input contracts.
- `menu-paper` and `menu-minestom` provide native inventory adapters for Paper/Folia and Minestom. Platform inventory operations are scheduled on the viewer's owning thread, and menu clicks cannot move items into or out of protected inventories.
- Kotlin DSL and Java builder examples for the unified menu API, plus independent Paper/Folia and Minestom consumer projects.
- The Gradle plugin can select menu modules and automatically adds the matching adapter and BOM-managed dependencies.

### Changed

- Replaced the previous Paper-only `Menu`, `PaginatedMenu`, `MenuClick`, `ClickHandler` and `Menus.install(plugin)` API with the unified session-based menu system. This is a source-breaking change for existing Paper menus; see Migration Guides (removed wiki page) and Inventory and Menus (removed wiki page).
- Added the menu artifacts and constraints to the Qavlen BOM while keeping the published library group and Java/Kotlin packages unchanged.
- Updated the Gradle plugin DSL, examples, compatibility notes and user documentation for the 0.5.6 release.
- Improved translation resource failures and REST client request lifecycle handling, with regression tests.
- Added consumer checks for JitPack artifacts and the public Gradle Plugin Portal marker.

### Documentation and developer experience

- Reworked the README into a short installation and first-use guide, with the Plugin Portal approval status clearly stated.
- Updated installation and module examples to the `0.5.6` release coordinates, and expanded the Gradle plugin DSL reference from its implementation.
- Added independent JitPack and Gradle Plugin Portal consumer projects. The Portal check remains pending until the exact plugin version is publicly listed.
- Added an offline local Markdown-link checker to CI and made wiki synchronization failures fail the workflow.
- Documented the plugin DSL and networking lifecycle and request behavior with additional KDoc.
- Added a fail-fast check for missing Gradle Plugin Portal credentials in the release workflow.

## 0.5.5 - 2026-12-11

### Added

- `game-api`, `game-paper`, `game-minestom`: optional platform-neutral game definitions, matches, teams, countdowns, events, score tracking, map voting, progression hooks, arena allocation/reset, player and world operations, presentation, resource-pack delivery, and platform schedulers. Paper/Folia and Minestom adapters are separate artifacts; core modules do not acquire Minecraft dependencies.
- Gradle plugin `io.github.quadrixyt18.qavlen`: managed module dependencies through `qavlen-bom`, KSP and javac command-processor setup, platform and game-adapter selection, Paper and Velocity metadata generation, Paper/Minestom development launch tasks, Shadow relocations, JAR verification, and diagnostics for missing processor plugins or invalid dependency scopes.
- The plugin defaults its Qavlen module version to its own release version and maps a plain semantic release such as `0.5.5` to the corresponding `v0.5.5` JitPack tag.
- Kotlin and Java examples for Paper and Minestom game integrations.

### Documentation

- Added Gradle plugin and game-framework guides, Kotlin and Java platform examples, and updated the compatibility matrix.

## 0.5.4 - 2026-11-20

### Added

- `storage`: SQLite support with `DatabaseType.SQLITE`. `database` is the path of the database file, host, port and credentials are ignored, and the pool uses a single connection. The driver is `org.xerial:sqlite-jdbc`.
- `storage`: `DatabaseDialect` with `MySQLDialect`, `PostgreSQLDialect` and `SQLiteDialect` quotes identifiers and maps JDBC column types per database; `dialect(type)` returns the dialect of a `DatabaseType`.
- `storage`: `DatabaseMigrationManager` moves the data to a new database when the configured database changes, for example from SQLite to MariaDB. Tables, columns, primary keys and rows are copied in batches into an empty target in one transaction, which is committed only when the row counts match. `DatabaseMigrationStateStore` records the active database without credentials and blocks further switches after an unfinished migration. Tables with auto-increment columns, foreign keys or secondary and unique indexes are rejected before anything is written.

## 0.5.3 - 2026-11-20

### Added

- `updater`: new module `qavlen-updater`. `UpdateChecker.modrinth`, `github` and `hangar` check whether a newer version of your plugin or application is published, with release channels, platform and Minecraft version filters, release and download links and release notes. Checks are asynchronous, share one request when concurrent, cache successful results, revalidate with `ETag`, respect rate limits (`429`, `Retry-After`, `X-RateLimit-Reset`) and report every problem as `UpdateResult.Failed`; versions that cannot be compared are never reported as up to date. Nothing is downloaded or installed.
- `updater`: `SemanticVersion` compares version numbers, orders pre-release markers and ignores platform labels such as `-velocity`.
- `network`: `RestClient.Builder.followRedirects(false)` returns redirects to the caller.

### Build

- Releases publish 16 modules.

## 0.5.2 - 2026-11-20

### Added

- `config`, `language`: placeholders can also be written as MiniMessage tags, `<player>` and `<coins:number>`, in configuration messages and translations. Values are inserted as text in both forms. Names that are MiniMessage tags (`red`, `bold`, ...) or not valid tag names (uppercase, dots) only work in braces.
- `config`, `language`: `{prefix}` renders the configured prefix like `<prefix>`. A placeholder named `prefix` passed by the caller replaces it.

### Fixed

- `config`: the message cache reuses a finished component only when no placeholder values are passed, so messages with tag placeholders always receive their values.

## 0.5.1 - 2026-11-20

### Changed

- `config`, `serialization`: `save()` keeps edits made to the file while the program runs instead of throwing `ConfigConflictException`. Edits and changes in memory are merged key by key, and the configuration takes the edits over. When both changed the same value, the file wins and the discarded change is logged. Only an edit that makes the file unreadable still throws `ConfigConflictException`, and nothing is written. `save(true)` still replaces the file.

### Added

- `config`: `ConfigMerge.merge(base, file, memory)`, the three-way merge `save()` uses.

## 0.5.0 - 2026-11-20

> **Behavior change:** `ConfigFile.save()` (`YamlConfig`, `JsonConfig`) no longer overwrites edits made to the file on disk since it was loaded. It throws `ConfigConflictException` instead. Call `reload()` before saving, or `save(true)` to replace the file deliberately.

### Added

- `serialization`: `TypedConfigOptions.Builder.bundled(classLoader)` and `bundled(resourceOwner)` use the resource with the file's name as the default file of a typed configuration. A missing file is created as an unchanged copy; later, keys only the resource has are added with its values, comments and quotes before the class defaults apply.
- `config`: `getComponent` caches parsed messages per file, and messages without placeholders as finished components. Every change of the values clears the cache. A file edited on disk is noticed at most once per second during lookups and reloaded, unless there are unsaved changes.
- `core`: `createIfMissing` and `readBundledResource`, used by both configuration APIs.
- `config`: `preserveYamlComments(previous, updated, bundled)` also gives new keys the comments of a bundled file.

### Changed

- `config`: `ConfigFile.save()` no longer overwrites edits made to the file on disk since it was loaded. It throws the new `ConfigConflictException`; `save(true)` replaces the file anyway. The `serialization` exception of the same name now extends it.
- `config`, `serialization`: rewriting a YAML file keeps the quotes of values and keys (`"text"`, `'text'`, `|` blocks) instead of normalizing them.

## 0.4.2 - 2026-11-20

### Added

- `config`: `YamlConfig.load(path, classLoader)` and `load(path, resourceOwner)`, and the same for `JsonConfig`, use the bundled resource with the target's file name as defaults. A missing file is created as an unchanged copy of the resource, comments and formatting included. An existing file only gains missing keys, with the resource's comments for them, and is written only when something was added. A missing or broken resource throws `ConfigException` before any file changes. `load(path)` is unchanged.
- `config`: loading no longer writes a file that was changed on disk while it was being loaded.

## 0.4.1 - 2026-11-20

> **Breaking change despite the patch version:** the `qavlen-adventure` artifact no longer exists. Replace it with `qavlen-language`, or with `qavlen-config` when you only render configuration texts. On Paper and Velocity, remove it without replacement. Class and package names are unchanged, so source code and code compiled against 0.4.0 keep working. See [Migrating from `qavlen-adventure`](https://github.com/QuadrixYT18/Qavlen/wiki/Adventure#migrating-from-qavlen-adventure).

### Added

- `config`: `getComponent` and `getComponentList` render MiniMessage values of any `ConfigSection`, `YamlConfig` or `JsonConfig` directly as Adventure components, for example `player.sendMessage(config.getComponent("welcome", "player" to name))`. Placeholder values (strings, numbers, `ComponentLike`) are inserted without being parsed and cannot inject tags. Missing keys throw `ConfigException`; `getComponentOrNull` is for optional texts. `<prefix>` renders the nearest `prefix` key from the message's section up to the root. Java callers pass placeholders as a `Map`.
- `config`: `MessageComponents` renders any MiniMessage text with the same rules, for example fields of typed configurations; `PlaceholderFormatter` customizes value formatting.
- `config`: `ValueFormatter.formatPlaceholder` formats a single placeholder including `choice` styles; `Translations.formatPlaceholder` delegates to it.

### Changed

- **Breaking:** the `qavlen-adventure` artifact is gone. `AdventureMessages` now ships with `qavlen-language`, and `qavlen-paper` and `qavlen-velocity` include it as before. Replace a direct `qavlen-adventure` dependency with `qavlen-language`. Package and class names are unchanged, so imports and code compiled against 0.4.0 keep working. `qavlen-language` declares the `qavlen-adventure` capability, so Gradle reports a conflict instead of loading `AdventureMessages` twice when the old artifact is still declared.
- `MessageTemplate` and `ValueFormatter` moved from `qavlen-language` to `qavlen-config` under their existing names. `qavlen-language` exposes `qavlen-config` as an API dependency, so nothing changes for its users.
- Adventure stays `compileOnly`: Paper and Velocity provide it, other applications add `adventure-api` and `adventure-text-minimessage`.

### Build

- Releases publish 15 modules.

## 0.4.0 - 2026-11-19

### Added

- `serialization`: typed configurations with `Configs.open` for Kotlin data classes, records and Java beans: files are created from defaults with `@Comment` comments, missing values are added without replacing existing ones, `update`/`save`/`reload`/`reloadIfModified` with validation before every change, protection against overwriting external edits, unknown-key policies, versioned migrations with backups, YAML, JSON and TOML, section binding with `prefix`, and environment, system property and map overrides that are never written to the file.
- `config`, `serialization`: comments written by people in YAML files are kept when Qavlen rewrites them (`preserveYamlComments`).
- `serialization`: validation annotations `@Range`, `@Length`, `@Pattern`, `@NotBlank` and `@Required` for configurations, plus custom `TypedValidator`s.
- `language`: `editableResources` keeps bundled translations as editable files and adds new keys on every load.
- `adventure`: `renderText` and `sendText` render MiniMessage texts from configuration values with safe placeholders.
- `storage`: `DatabaseSettings`, `DatabaseType` and `Database.connect(settings)` for connection settings inside configurations.
- `core`: `backupFile`; `config`: `ConfigSection.of` for detached trees.
- `commands`: `CommandCondition` and `Builder.condition` for requirements beyond permissions; `@Require` for annotated commands.
- `commands`: generated help with `CommandDispatcher.help`, `sendHelp` and `CommandContext.sendHelp`, translated per source.
- `commands`: length limits for text arguments with `ArgumentTypes.word(min, max)`, `greedyString(min, max)` and `@Length`; enforced on Paper, Velocity and Discord.
- `commands`: `CommandDispatcher.reportError` and `describe` for platform adapters.
- `config`: `ConfigSchema` with required and optional typed values, ranges, choices and detection of unknown keys; `ConfigOptions.Builder.schema`.
- `language`: `validate()` also reports keys that only exist outside the default locale; `validate(requiredKeys)` and `isTranslated` check keys your code needs; templates inside `choice` patterns are checked when loading.
- `commands`: `CommandDispatcher.translationIssues()` reports command texts a language in use cannot show.
- `config`: change listeners with `ConfigFile.addListener` and `reloadIfModified()` for cheap hot reloading.

### Build

- Tags run release checks: version and changelog match the tag, the full build and API checks pass, and JitPack publishes all modules.
- Binary compatibility of every published module is checked against recorded API dumps (`api/*.api`).
- Java consumer tests in `tests/java-api` exercise the public API from plain Java.

### Fixed

- `serialization`: null values in TOML files are only left out when reading the file back gives the same value; otherwise saving fails with the affected paths instead of silently replacing them with defaults.
- `serialization`: `ConfigBinding.bind` checks validation annotations, like `Configs.open`.
- `config`: YAML decimals keep their full precision instead of being rounded to `Double`.
- `commands-processor`: `@Permission` on an `@Execute` method was ignored. It now applies, and combinations that would silently restrict subcommands are reported at compile time.
- `commands`: a failing error handler no longer prevents the failure message from being sent.

## 0.3.1 - 2026-11-19

### Added

- `commands`: `Cooldowns.tryStart` starts a cooldown atomically.
- `network`: `RestClient` is `AutoCloseable` and limits response bodies with `Builder.maxResponseSize` (16 MiB by default); larger responses fail with `HttpResponseTooLargeException`.
- `storage`: `Database.Builder.queryTimeout` cancels statements that run too long.
- `commands`: `CommandDispatcher.suggestions` filters argument suggestions by prefix; Paper, Velocity and Discord now share it.

### Fixed

- `cache-redis`: entries that no longer match the value class, for example after an update, are deleted and treated as misses instead of failing every read.
- `storage`: asynchronous calls after `close()` complete exceptionally instead of throwing, and a failure while restoring auto-commit no longer hides the error that rolled back a transaction.
- `commands-processor`: the javac processor now picks up `@Subcommand` and `@Execute` methods inherited from base classes, as the KSP processor already did.
- `commands`, `brigadier`, `jda`: an exception in a custom `ArgumentType.suggest` is logged and yields no suggestions instead of breaking tab completion or Discord autocomplete.
- `jda`: interactions that arrive after `close()` are ignored instead of throwing on JDA's event thread, unexpected exceptions while reading options are reported, and `close()` waits for running executors before stopping the deferral timer.
- `commands`: cooldowns are reserved atomically before a command runs, so concurrent executions on Velocity or Discord can no longer bypass them; failed executions still do not consume the cooldown. Expired cooldowns are purged automatically.
- `core`: `writeAtomically` flushes the file to disk before replacing the target, keeps the target's POSIX permissions and writes through symbolic links instead of replacing them.
- `config`: migrations are saved even when `writeDefaults(false)` is set; previously they ran again on every load.
- `config`: migration backups never overwrite an existing backup from the same second.
- `config`: unquoted YAML dates such as `2025-01-01` stay text; previously they were rewritten as a different timestamp string on save.
- `config`: integers beyond the `Long` range stay numbers instead of turning into strings, and JSON numbers keep their full precision.

## 0.3.0 - 2026-11-19

### Added

- `serialization`: `ConfigBinding` reads configuration sections into Kotlin data classes, records and Java beans and writes them back, with kebab-case keys, compact durations, case-insensitive enums and error messages that name the full path.
- `serialization`: `JsonCodec.Builder.propertyNaming` and `caseInsensitiveEnums`.

### Changed

- `serialization` now depends on `config`.

## 0.2.0 - 2026-11-19

### Added

- `paper`: `ItemBuilder` for item stacks based on the data component API, with translated, non-italic names and lore.
- `paper`: `PluginChannel`, the backend counterpart of the Velocity plugin messaging channel.
- `adventure`: `AdventureMessages.renderLines` renders multi-line translations as one component per line.

### Changed

- `brigadier`: incomplete commands on Paper and Velocity reply with the translated usage line instead of the platform's generic error.
- `commands`: `CommandDispatcher.usage(path)` is public.

## 0.1.0 - 2026-11-19

### Added

- `core`: resource scopes, atomic file writes and compact duration parsing.
- `config`: YAML and JSON files with typed access, non-destructive default merging, validation, versioned migrations with backups, safe reloads and atomic saves.
- `language`: translations from YAML, JSON and properties files with locale fallbacks, namespaces, typed placeholders, plural forms, validation and atomic reloads.
- `commands`: command definitions, typed arguments, permissions, cooldowns, suggestions and localized error messages in English and German.
- `commands-processor`: KSP and javac annotation processing with compile-time validation.
- `adventure`: MiniMessage rendering with literal placeholder values and prefixes.
- `paper`: Brigadier commands through the lifecycle API, menus with pagination, Folia-aware scheduler, event subscriptions, persistent data keys and safe teleports.
- `velocity`: Brigadier commands and plugin messaging channels.
- `jda`: slash commands with subcommand groups, localized descriptions, autocomplete, automatic deferral and change-aware registration.
- `storage`, `cache`, `cache-redis`, `serialization`, `network`, `scheduler`.
- Examples for plain JVM, Paper, Velocity and JDA in Kotlin and Java.

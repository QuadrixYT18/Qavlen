# Contributing

Qavlen is a Kotlin-first set of libraries with Java-facing APIs and optional platform modules. Keep changes focused, preserve module boundaries and discuss larger API or architecture changes in an issue before implementing them.

## Repository layout

- Library projects live under `modules/`. The project path, artifact ID and physical directory are listed in `gradle/library-modules.txt`.
- Platform integrations live under `modules/platform/` (`paper`, `velocity`, `jda`).
- The optional Game API and adapters live under `modules/game/`; the API module must remain platform-neutral.
- `gradle-plugin/` contains the public Gradle plugin and its TestKit suite.
- `examples/` contains Kotlin and Java consumer projects.
- Public guides are maintained in `docs/gitbook/` (English and German) and published through GitBook Git Sync.

## Module responsibilities

The manifest has three space-separated columns: Gradle project path without the leading colon, artifact ID, and directory relative to `modules/`. For example, `commands qavlen-commands commands/api` keeps `:commands` as the Gradle path. Directory moves do not change published coordinates.

- `modules/core` includes scheduling. `modules/config` includes serialization and localization.
- `modules/commands/api` contains commands and Brigadier. `modules/commands/processor` generates KSP and javac descriptors.
- `modules/storage/sql`, `sqlite` and `mongodb` contain storage integrations. `modules/cache/local` and `redis` contain cache implementations.
- `modules/network` provides HTTP and messaging utilities. `modules/updater` contains update checks and Paper staging.
- `modules/platform/` contains Paper, Velocity and JDA integrations. `modules/game/` and `modules/menu/` contain their shared code and platform adapters.
- `bom` aligns published module versions. `tests/java-api` exercises Java-facing public APIs.

Keep platform APIs out of neutral modules and keep adapters optional. Add a dependency to the narrowest module that needs it.

## Development setup

Use JDK 25. The checked-in Gradle Wrapper selects Gradle 9.9.1. No global Gradle installation is needed.

```powershell
.\gradlew.bat build
```

Useful focused checks:

```powershell
.\gradlew.bat :config:test :commands:test
.\gradlew.bat :gradle-plugin:test
.\gradlew.bat ktlintCheck detekt
.\gradlew.bat checkKotlinAbi
python scripts/check-doc-links.py
```

Redis integration tests run when `REDIS_URL` points to a running Redis instance. Gradle Plugin TestKit creates an isolated Maven repository for fixtures; tests must not rely on Maven Local.

## Adding or changing a module

1. Reuse an existing module when the new API belongs there; avoid adding dependencies to general modules for platform-specific features.
2. Register a new module in `gradle/library-modules.txt`, apply the repository conventions and add only required dependencies. Settings, the BOM and the plugin read the manifest.
3. Add unit tests for behavior and plain-Java coverage for Java-facing API changes.
4. Update the relevant guides and the unreleased changelog section.
5. Run the focused module check, then the full build when practical.

## Public API and ABI

Public Kotlin APIs use explicit visibility and types. Document contracts that are not clear from signatures, especially threading, lifecycle, nullability, resource ownership, asynchronous completion and failure behavior. Java callers should not need Kotlin function types, `Pair` or `Unit` in required APIs.

API dumps are maintained in module `api/` directories. For an intentional public signature change, run `updateKotlinAbi`, review every changed dump, and include those changes with the implementation. Do not update dumps merely to silence an ABI check.

## Code and tests

- Keep platform adapters independent of each other and keep optional modules optional.
- Prefer direct APIs and small abstractions over reflection or generic frameworks.
- Add tests for behavior changes and failure cases; do not weaken existing assertions to get a green build.
- Keep examples aligned with supported APIs and use placeholders for credentials.
- Run `ktlintFormat` before submitting formatting-sensitive changes; use `ktlintCheck` and `detekt` to verify them.

## Pull requests

Use a focused English Conventional Commit subject, for example `fix(cache): close redis client after failed setup`. Explain the user-visible change, note any API or compatibility impact, and list the checks actually run. Do not claim server runtime validation unless it was performed.

## Releases

Qavlen releases are started by a final `chore: release X.Y.Z` commit pushed to `master`; do not create tags or releases manually. See [the maintainer release guide](.github/RELEASING.md) for the commit sequence, automatic checks, publication steps, and safe recovery from a partial run.

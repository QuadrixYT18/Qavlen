# Troubleshooting

## Plugin not found

**Error:** `Plugin [id: 'io.github.quadrixyt18.qavlen', version: '0.5.9'] was not found`

1. Confirm the requested plugin ID and version appear in the Plugin Portal listing. A not-yet-listed version cannot resolve from `plugins {}`.
2. Add `gradlePluginPortal()` to `pluginManagement.repositories` in `settings.gradle.kts`.
3. Check that the ID and version exactly match the Portal listing.
4. If the requested version is not listed, use the manual JitPack setup in [Installation](Installation).

## JitPack dependencies cannot be resolved

**Error:** `Could not find com.github.QuadrixYT18.Qavlen:qavlen-bom:<version>`

- Add `maven("https://jitpack.io")` to dependency resolution in `settings.gradle.kts` when repository mode is centralized.
- Use `v0.5.9` for the BOM or other direct Qavlen library dependencies. Keep `0.5.9` in `plugins {}`.
- The Gradle plugin maps a numeric release such as `0.5.9` to `v0.5.9`. To override its default library version, set `qavlen { version.set("0.5.9") }`; use an existing JitPack tag, branch snapshot or commit hash.
- Open the JitPack build log for the exact tag and check that all module JARs and `qavlen-bom` were published.

## Wrong Java version

**Error:** `UnsupportedClassVersionError` or `Execution failed for task ...: Kotlin compilation ... JVM target`

Qavlen 0.5.9 is built for Java 25. Install JDK 25 and make Gradle use it (`./gradlew --version`). `developmentJavaVersion` changes only Qavlen's local server launch tasks; it does not lower the library bytecode target.

## Missing KSP plugin

**Error:** `The Qavlen KSP processor is selected, but the 'com.google.devtools.ksp' plugin is not applied.`

For Kotlin commands, apply both Kotlin JVM and KSP in `plugins {}`, then select `processors { commandsKsp() }`. The Qavlen plugin does not apply KSP automatically.

## Missing command processor

**Symptom:** command annotations compile, but generated command bindings are absent.

Select `processors { commandsKsp() }` for Kotlin or `processors { commandsJavac() }` for Java. The helper adds `qavlen-commands-processor`; add only one matching processor path. For manual dependencies, use `ksp` or `annotationProcessor`, not `implementation`.

## Invalid platform or adapter selection

**Error:** `The game-paper adapter requires platform('paper').` or a missing platform module diagnostic.

Select one platform with `platform("paper")`, `platform("velocity")`, `platform("minestom")`, `platform("jda")`, or `platform("standalone")`. `game()` adds the Paper or Minestom adapter only for those targets. Velocity and JDA game adapters are not included in 0.5.9.

## Platform API is missing

**Error:** `Unresolved reference: org.bukkit...`, `com.velocitypowered...`, or `net.minestom...`

Qavlen platform artifacts do not bundle their server APIs. Add Paper or Velocity APIs as `compileOnly`; add Minestom as `implementation` for a standalone server. A JDA application also declares JDA with `implementation`. See [Installation](Installation).

## Shadow and relocation issues

If Gradle reports `Could not create task ':shadowJar'` followed by `NamedDomainObjectProvider.configure(Action)` with Qavlen 0.5.9, follow the [Paper quickstart's standalone Shadow task](Paper-Quickstart#2-configure-the-build). If you already have a Shadow build, use the [manual BOM setup](Installation#gradle).

**Symptom:** duplicate service-file warnings, Kotlin metadata warnings or `NoClassDefFoundError` after deployment.

- Keep platform APIs on `compileOnly` so they are not bundled.
- Apply Shadow and build the `shadowJar` artifact; do not deploy the thin `jar` if your plugin needs Qavlen classes bundled.
- Relocate Qavlen into your own package namespace. If you use SQLite, keep the `org.sqlite` package and its native resources intact.
- Merge Java service descriptors. Qavlen's plugin and examples use targeted duplicate strategies for `META-INF/services/**` and `.kotlin_module` resources.
- On Paper, Kotlin can be declared in Paper's `libraries`; on Velocity, bundle and relocate Kotlin when the plugin uses it.

## Missing plugin metadata

**Error:** `Paper JAR is missing plugin.yml or paper-plugin.yml` or `Velocity JAR is missing velocity-plugin.json`.

Either keep valid metadata under `src/main/resources` or configure the matching `qavlen.paper` or `qavlen.velocity` block with a main class and `generateMetadata.set(true)`. The generated file is attached to `processResources`; build the JAR after enabling it. Check the JAR with `qavlenVerifyJar`.

## Configuration Cache problems

Run the failing task with `--configuration-cache` and read Gradle's report under `build/reports/configuration-cache/`. The Qavlen plugin's tested tasks support the cache, but another plugin or build script may be responsible. Update or configure that plugin separately, then repeat the same task twice and confirm Gradle reuses the cache. Report a Qavlen issue with the minimal task and report if the failure points into Qavlen's implementation.

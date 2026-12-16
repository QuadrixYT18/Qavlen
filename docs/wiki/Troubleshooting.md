# Troubleshooting

**English** · [Deutsch am Ende der Seite](#deutsch)

## Plugin not found

**Error:** `Plugin [id: 'io.github.quadrixyt18.qavlen', version: '0.6.2'] was not found`

1. Confirm the requested plugin ID and version appear in the Plugin Portal listing. A not-yet-listed version cannot resolve from `plugins {}`.
2. Add `gradlePluginPortal()` to `pluginManagement.repositories` in `settings.gradle.kts`.
3. Check that the ID and version exactly match the Portal listing.
4. If the requested version is not listed, use the manual JitPack setup in [Installation](Installation.md).

## JitPack dependencies cannot be resolved

**Error:** `Could not find com.github.QuadrixYT18.Qavlen:qavlen-bom:<version>`

- Apply Qavlen in `settings.gradle.kts` for automatic centralized repository setup. If automation is disabled, include JitPack in the effective dependency repositories.
- Use `v0.6.2` for the BOM or other direct Qavlen library dependencies. Keep `0.6.2` in `plugins {}`.
- The Gradle plugin maps a numeric release such as `0.6.2` to `v0.6.2`. To override its default library version, set `qavlen { version.set("0.6.2") }`; use an existing JitPack tag, branch snapshot or commit hash.
- Open the JitPack build log for the exact tag and check that all module JARs and `qavlen-bom` were published.

## Wrong Java version

**Error:** `UnsupportedClassVersionError` or `Execution failed for task ...: Kotlin compilation ... JVM target`

Qavlen 0.6.2 is built for Java 25. Install JDK 25 and make Gradle use it (`./gradlew --version`). `developmentJavaVersion` changes only Qavlen's local server launch tasks; it does not lower the library bytecode target.

## Missing command processor

**Symptom:** command annotations compile, but generated command bindings are absent.

Selecting Paper, Velocity or JDA enables automatic command processing. Qavlen
applies KSP for Kotlin and configures javac for Java. If discovery is disabled,
select `commands()` in the Gradle DSL. For manual dependencies, use `ksp` or
`annotationProcessor`, not `implementation`.

## Invalid platform or adapter selection

**Error:** `The game-paper adapter requires platform('paper').` or a missing platform module diagnostic.

Select one platform with `platform("paper")`, `platform("velocity")`, `platform("minestom")`, `platform("jda")`, or `platform("standalone")`. `game()` adds the Paper or Minestom adapter only for those targets. For Velocity or JDA, use the neutral game API if your application provides its own integration.

## Platform API is missing

**Error:** `Unresolved reference: org.bukkit...`, `com.velocitypowered...`, or `net.minestom...`

Qavlen platform artifacts do not bundle their server APIs. Add Paper or Velocity APIs as `compileOnly`; add Minestom as `implementation` for a standalone server. A JDA application also declares JDA with `implementation`. See [Installation](Installation.md).

## Shadow and relocation issues

Selecting `platform("paper")` applies and configures Shadow automatically. Run
`assemble` to build the shaded jar and `qavlenVerifyJar` to inspect it. Use
`qavlen.autoShadow=false` only when your project handles packaging itself.

**Symptom:** duplicate service-file warnings, Kotlin metadata warnings or `NoClassDefFoundError` after deployment.

- Keep platform APIs on `compileOnly` so they are not bundled.
- Deploy the shaded `-all.jar`, not the thin JAR.
- Qavlen is relocated to a project-specific package automatically. If you use SQLite, keep the `org.sqlite` package and its native resources intact.
- Merge Java service descriptors. Qavlen's plugin and examples use targeted duplicate strategies for `META-INF/services/**` and `.kotlin_module` resources.
- On Paper, Kotlin can be declared in Paper's `libraries`; on Velocity, bundle and relocate Kotlin when the plugin uses it.

## Missing plugin metadata

**Error:** `Paper JAR is missing plugin.yml or paper-plugin.yml` or `Velocity JAR is missing velocity-plugin.json`.

Either keep valid metadata under `src/main/resources` or configure the matching `qavlen.paper` or `qavlen.velocity` block with a main class and `generateMetadata.set(true)`. The generated file is attached to `processResources`; build the JAR after enabling it. Check the JAR with `qavlenVerifyJar`.

## Configuration Cache problems

Run the failing task with `--configuration-cache` and read Gradle's report under `build/reports/configuration-cache/`. The Qavlen plugin's tested tasks support the cache, but another plugin or build script may be responsible. Update or configure that plugin separately, then repeat the same task twice and confirm Gradle reuses the cache. Report a Qavlen issue with the minimal task and report if the failure points into Qavlen's implementation.

## Deutsch

Bei Plugin-Auflösungsfehlern prüfe zuerst, ob Qavlen einmal in `settings.gradle(.kts)` eingetragen ist und ob die zentrale Repository-Policy zum gewählten `RepositoriesMode` passt. Für Kotlin-Commands lädt das Plugin KSP, für Java den javac-Prozessor. Bei Paper wählt `platform("paper", ...)` die API und richtet Shadow ein; `autoShadow.set(false)` deaktiviert das, falls dein Build bereits selbst packt. Kontrolliere außerdem Java-Toolchain, Plattformversion und generierte Metadaten. Die Abschnitte oben nennen konkrete Fehlermeldungen und Abhilfen.

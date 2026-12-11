# Paper example (Kotlin)

A Paper plugin with Brigadier commands, MiniMessage translations with a prefix, a paginated menu with translated item icons built by `ItemBuilder`, persistent data and Folia-aware scheduling.

```shell
./gradlew :examples:paper-kotlin:shadowJar
```

Copy the jar from `build/libs` into the server's `plugins` folder. The Kotlin standard library is not bundled; Paper downloads it through the `libraries` entry in `plugin.yml`. Qavlen and its dependencies are relocated below `com.example.qavlen.libs`.

The example also prepares a two-team arena, teleports joining players to their team spawn, and allows a disconnected player 30 seconds to reconnect. On Folia, preload `qavlen-example-arena` before the plugin starts; the adapter cannot create or unload worlds at runtime there. On regular Paper, leave that world name unused so the adapter can create it. The platform-neutral API stays in `qavlen-game-api`; the Paper scheduler and game adapter are explicit module dependencies.

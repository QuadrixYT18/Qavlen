# Minestom example (Kotlin)

A standalone Minestom server using Qavlen's game adapter. It creates an arena instance, configures two teams, automatically starts a round after the configured player countdown, displays a player scoreboard, and allows a disconnected player 30 seconds to reconnect.

Run the application with:

```shell
./gradlew :examples:minestom-kotlin:run
```

The example listens on `0.0.0.0:25565`. The `qavlen-game-minestom` dependency is explicit and optional; it does not add Minestom to Qavlen's platform-neutral game API.

In game, `/menu` opens the welcome menu and `/tell <player> <text>` sends a private message. Both are registered with `MinestomCommands` from `qavlen-minestom`. The example allows every command for every player (`MinestomPermissions.ALLOW_ALL`), which is meant for development only.

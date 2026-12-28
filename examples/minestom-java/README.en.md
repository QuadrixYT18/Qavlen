# Minestom example (Java)

A standalone Java Minestom server using Qavlen's game adapter and Java-facing builders and facades. It creates an arena instance, configures two teams, starts a round after the player countdown, displays a scoreboard, and allows a disconnected player 30 seconds to reconnect.

Run the application with:

```shell
./gradlew :examples:minestom-java:run
```

The example listens on `0.0.0.0:25565`. The adapter is an explicit dependency; the shared game API remains independent of Minestom.

In game, `/menu` opens the welcome menu and `/tell <player> <text>` sends a private message. Both are registered with `MinestomCommands` from `qavlen-minestom`. The example allows every command for every player (`MinestomPermissions.ALLOW_ALL`), which is meant for development only.

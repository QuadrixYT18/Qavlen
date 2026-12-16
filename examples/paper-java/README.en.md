# Paper example (Java)

A small Java plugin with an annotated `/heal [player]` command and an event handler registered without a listener class.

```shell
./gradlew :examples:paper-java:shadowJar
```

The example also prepares a two-team arena, teleports joining players to their team spawn, and allows disconnected players 30 seconds to reconnect. On Folia, preload `qavlen-java-example-arena` before the plugin starts; the adapter cannot create or unload worlds at runtime there. On regular Paper, leave that world name unused so the adapter can create it. Java-facing builders and static facades keep game, player and presentation IDs easy to use from Java.

# Minestom server that updates itself

A small Minestom server with `/version` and `/update check|restart`. It shows the complete setup of `StandaloneUpdates` and the `UpdateLauncher`: one executable server JAR, a separate folder with the launcher, and a restart that installs a staged update.

## Build

```shell
./gradlew shadowJar qavlenLauncherJars
```

- `build/libs/minestom-updater-1.0.0-all.jar` is the server as one executable JAR. The Qavlen Gradle plugin applies Shadow for Minestom and takes the `Main-Class` from `application { mainClass }`.
- `build/qavlen/launcher/` holds the updater and its libraries.

`./gradlew verifyBundle` builds both and checks them. The Qavlen CI runs it against the published artifacts.

## Run

Copy the JAR as `server.jar` and the `launcher` folder next to each other, then start through the launcher instead of `java -jar`:

```shell
java -cp "launcher/*" de.quadrixyt.qavlen.updater.launcher.UpdateLauncher --app server.jar --jvm -Xmx1G
```

Before every start the launcher installs a staged update. If it cannot, it starts the version you have. Keep the `launcher` folder separate from `server.jar`, because on Windows a JVM that has the JAR open blocks replacing it.

## Try it

1. Set `REPOSITORY` in `Main.kt` to a GitHub repository whose releases contain the server JAR (`owner/name`) and give a release a higher version tag than `version` in `build.gradle.kts`.
2. In the server console, `update check` finds, downloads and stages the release. Players cannot run `/update`, because Minestom has no permissions by default and Qavlen only trusts the console.
3. `update restart` stops the server cleanly and exits with code 75. The launcher installs the update into `server.jar`, keeps the old JAR in `.qavlen-updates/backups` and starts the new version. `/version` shows it.

When the server runs from an IDE there is no JAR, so updates are switched off with a message and everything else works.

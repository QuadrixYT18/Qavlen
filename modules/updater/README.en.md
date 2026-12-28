# Qavlen Updater

**English** · [Deutsch](README.md)

The updater checks releases from GitHub, Modrinth and Hangar. Custom sources can use the update API. Paper and Folia stage validated JARs in the native update directory. Velocity, Minestom and JDA need an external launcher to install an update after the JVM exits.

## Installation

Select `updater()` in the Qavlen Gradle plugin's `modules` block. For Paper, also select `platform("paper", "26.3")`. The [updater guide](../../docs/gitbook/en/modules/updater.md) covers sources, checks and recovery.

## Local Paper updates

A trusted local JAR can be staged without uploading it. Its plugin name and main class must match the installed plugin, and its version must be newer. Qavlen validates the JAR and backs up the installed version before writing to the configured Paper update directory.

```kotlin
val staged = PaperUpdates.stageLocal(plugin, Path.of("releases", "Example.jar"))
plugin.logger.info("Ready for the next start: ${staged.file}")
```

```java
StagedUpdate staged = PaperUpdates.stageLocal(plugin, Path.of("releases", "Example.jar"));
plugin.getLogger().info("Ready for the next start: " + staged.getFile());
```

The call performs synchronous file I/O. Run it outside the server thread and only use JARs from trusted sources. Paper installs the update at the next regular start. A disabled update directory or a collision causes the call to fail.

## External launcher

Configure `UpdateWorkflowOptions` with the installed JAR, a separate staging directory and an explicit manifest path. The launcher must run after the application exits on the same host and in the same PID namespace. Restrict write access to the installation and update directories.

This Linux or macOS launcher assumes the application is `app.jar`, the installer dependencies are in `lib/` and the manifest is `updates/my-app.properties`.

```sh
#!/bin/sh
set -u
java -jar ./app.jar "$@"
app_status=$?
if [ -f ./updates/my-app.properties ]; then
    java -cp './lib/*' de.quadrixyt.qavlen.updater.UpdateInstallerMain \
        ./updates/my-app.properties . ./app.jar || exit "$?"
fi
exit "$app_status"
```

The Windows PowerShell equivalent follows the same steps.

```powershell
& java -jar .\app.jar @args
$appStatus = $LASTEXITCODE
if (Test-Path -LiteralPath '.\updates\my-app.properties' -PathType Leaf) {
    & java -cp '.\lib\*' de.quadrixyt.qavlen.updater.UpdateInstallerMain '.\updates\my-app.properties' '.' '.\app.jar'
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
exit $appStatus
```

The installer checks the process state and checksums. Start the new version through the normal launcher afterwards. The [updater guide](../../docs/gitbook/en/modules/updater.md) explains exit codes and restoring backups.

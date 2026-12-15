# Running staged updates with an external launcher

Use the external installer for Velocity plugins, Minestom servers and JDA
applications. On Paper and Folia, use the native restart procedure provided by
the Paper integration in `qavlen-updater`.

Configure `UpdateWorkflowOptions` with the running JAR as `installedArtifact`
and a separate `installDirectory` under that JAR's parent. For the examples below,
use `app.jar`, `updates/`, and an explicit `manifestPath` of
`updates/my-app.properties`. Turn on `autoDownload` and `installOnRestart` to
enable automatic staging when the checker finds a release. Manual staging uses
the same manifest and installer. Leave the staging and installation directories
writable by trusted processes only and use real paths without symlinks. Keep
the application and installer on the same host and in the same PID namespace.

Put `updater` and its runtime dependencies on a launcher-specific classpath
outside the application's staged JAR. The examples use Java's `lib/*` classpath
wildcard with those dependencies in the adjacent `lib/` directory. Run from
the installation directory. The trusted launcher supplies the expected JAR
path as a third installer argument. The installer checks the original process
ID and start time, so it only applies an update once that JVM has stopped.

## Linux and macOS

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

## Windows PowerShell

```powershell
& java -jar .\app.jar @args
$appStatus = $LASTEXITCODE

if (Test-Path -LiteralPath '.\updates\my-app.properties' -PathType Leaf) {
    & java -cp '.\lib\*' de.quadrixyt.qavlen.updater.UpdateInstallerMain '.\updates\my-app.properties' '.' '.\app.jar'
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

exit $appStatus
```

The launcher exits after installation. Start the new JAR on the next normal
launch or configure a supervisor to restart it. For Velocity, launch the
proxy JAR first and set the installer root to `plugins/` and expected target
to the particular plugin JAR. Put that plugin's update directory and manifest
under `plugins/`.

Container deployments with immutable application files should update their
image and redeploy. For file-based updates in containers, keep the target JAR,
staging files and manifest on a writable volume and run the installer in the
same PID namespace after the application process exits.

## Installation and recovery

| Exit code | Result |
| --- | --- |
| 0 | Update installed, or the receipt and installed bytes confirm an earlier installation. |
| 3 | The original JVM is still running. Wait for it to exit. |
| 4 | The manifest or artifact validation failed. A first run with no manifest also returns 4. |
| 5 | A filesystem operation failed. The staged manifest remains available for diagnosis and retry. |
| 6 | Another update operation holds the file lock. |

The manifest records the SHA-256 of both the staged release and the installed
JAR at staging time. A local repair or unrelated update that changes the
installed bytes invalidates that pending replacement. The application can
call `verifyInstallation` after startup to confirm the installed release.

The installer retains a sibling backup named
`app.jar.qavlen-<original-sha256>.bak`. The installation receipt
`updates/my-app.properties.installed` records its path as `backup`. If the new
version fails to start, stop its JVM, select the recorded backup and verify
its SHA-256 against the filename. Restore by copying it to a new temporary
file in the installation directory and atomically replacing the JAR.

```sh
expected='<original-sha256>'
backup="./app.jar.qavlen-$expected.bak"
if command -v sha256sum >/dev/null 2>&1; then
    hash_line=$(sha256sum "$backup") || exit 1
else
    hash_line=$(shasum -a 256 "$backup") || exit 1
fi
[ "${hash_line%% *}" = "$expected" ] || exit 1
temporary=$(mktemp ./app.jar.rollback.XXXXXX) || exit 1
cp "$backup" "$temporary" && mv -f "$temporary" ./app.jar || {
    rm -f "$temporary"
    exit 1
}
```

```powershell
$expected = '<original-sha256>'
$backup = ".\app.jar.qavlen-$expected.bak"
if ((Get-FileHash -LiteralPath $backup -Algorithm SHA256 -ErrorAction Stop).Hash -ne $expected) {
    throw 'The backup checksum does not match the recorded original.'
}
$temporary = Join-Path (Get-Location).Path ('qavlen-rollback-' + [Guid]::NewGuid() + '.tmp')
Copy-Item -LiteralPath $backup -Destination $temporary -ErrorAction Stop
[System.IO.File]::Replace($temporary, (Resolve-Path -LiteralPath '.\app.jar').Path, [NullString]::Value)
```

The receipt only confirms installation while its SHA-256 matches the current
JAR. Keep the backup until the new version has passed startup checks.

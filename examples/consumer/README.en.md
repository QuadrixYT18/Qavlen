# Independent consumer projects

These builds exercise the same dependencies as an application outside the Qavlen repository. They require JDK 25 and default to the 0.6.1 release coordinates.

| Project | What it checks |
| --- | --- |
| `manual-jvm` | Direct Gradle integration with the JitPack BOM |
| `plugin-smoke` | Gradle plugin, automatic project repositories, and a runnable Kotlin configuration example |
| [menus](menus/README.md) | Kotlin and Java on Paper/Folia and Minestom with strict central repositories |
| [updater](updater/README.md) | Kotlin and Java Paper plugins with prefer-settings repository mode and Shadow |
| [minestom-updater](minestom-updater/README.en.md) | A Minestom server that updates itself with `StandaloneUpdates` and the `UpdateLauncher` |

## Verify a local publication

From the repository root on Windows:

```powershell
$repo = Join-Path ([System.IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString())
.\gradlew.bat publishToMavenLocal -x test "-Dmaven.repo.local=$repo"
.\gradlew.bat -p examples/consumer/plugin-smoke run "-PqavlenVerificationRepository=$repo" "-PqavlenVerificationVersion=0.6.1"
.\gradlew.bat -p examples/consumer/menus build :paper-java:qavlenVerifyJar :paper-kotlin:qavlenVerifyJar "-PqavlenVerificationRepository=$repo" "-PqavlenVerificationVersion=0.6.1"
```

Use the equivalent `./gradlew` commands on macOS and Linux, or run `bash scripts/check-consumers.sh` from the repository root to verify all four builds and the BOM. The override supplies both the Gradle plugin publication and the Qavlen libraries. Public consumer checks use the Plugin Portal and JitPack after release.

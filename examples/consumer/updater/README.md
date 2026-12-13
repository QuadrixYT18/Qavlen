# GitHub auto-updater demos for Paper and Folia

These independent Kotlin and Java consumer projects use the public Qavlen Gradle plugin, configure Qavlen's YAML and Paper command APIs, and package their dependencies with Shadow. Build with JDK 25 from this directory after the Qavlen 0.5.9 publications are available.

```powershell
..\..\..\gradlew.bat -p . build
```

1. Install either `paper-kotlin/build/libs/QavlenUpdaterKotlin-1.0.0.jar` or `paper-java/build/libs/QavlenUpdaterJava-1.0.0.jar` in the server's plugin directory. Use the JAR without the `-unshaded` suffix.
2. Start the server once to create the demo's `config.yml`. Set `github.repository` to the GitHub repository that publishes this demo. For a private repository, supply a read-only token through the server process's `QAVLEN_GITHUB_TOKEN` environment variable.
3. Build the first update with `..\..\..\gradlew.bat -p . -PdemoVersion=1.1.0 build`. Attach the shaded JAR for the same language to a GitHub Release tagged `v1.1.0`. Keep the plugin descriptor's name and entry point fixed, and keep the descriptor version aligned with the release tag. The default asset pattern only selects JARs prefixed with the demo's own plugin name. Set `github.asset-pattern` to a stricter regex when a release publishes multiple matching assets.
4. Set `auto-download: true` and `install-on-restart: true` to opt in to both steps. Restart once to apply configuration, then watch `/qupdatestatus` from the server console or an account with `qavlen.updater.demo.status`. `READY_TO_INSTALL` means the update is staged for the next regular startup. During that startup, the adapter verifies the running version and original JAR digest and logs a successful installation.

Paper 26.3 build 256 looks for an update by the descriptor's plugin name. It copies that JAR over the old file, renames the installed file to the staging file's name, and then removes the staged file. For example, `plugins/update/QavlenUpdaterKotlin-1.1.0.jar` becomes `plugins/QavlenUpdaterKotlin-1.1.0.jar`. The update directory is resolved from the configured plugin directory and `settings.update-folder` in `bukkit.yml`. A blank setting disables native staging. Qavlen rejects collisions with an installed sibling and rejects a second update JAR for the same plugin.

The demo keeps up to three prior JAR backups in its plugin data directory by default. To restore one, stop the server, disable `install-on-restart`, remove the failed JAR and any staged JAR for that plugin, and copy the verified backup into the plugin directory. If present, archive `.qavlen-updates/pending.properties` from the plugin's data directory before starting the server so it won't report the abandoned update. With a read-only plugin or update directory, leave installation disabled and update the container image or deployment on the host.

- [Paper update documentation](https://docs.papermc.io/paper/updating/)
- [Paper 26.3 build 256 source for applying the update](https://github.com/PaperMC/Paper/blob/1eda666f33904ba17fd5c14973a3ea62eca10b0c/paper-server/src/main/java/io/papermc/paper/plugin/provider/source/FileProviderSource.java)
- [Paper 26.3 build 256 source for resolving the update directory](https://github.com/PaperMC/Paper/blob/1eda666f33904ba17fd5c14973a3ea62eca10b0c/paper-server/src/main/java/io/papermc/paper/plugin/PluginInitializerManager.java)

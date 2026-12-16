---
icon: rocket
---

# Quickstart: Paper plugin

In four steps you get a deployable Paper plugin that reads a YAML config and logs a message. You need **JDK 25** and the Gradle wrapper.

## 1. Apply Qavlen in settings

`settings.gradle.kts`

```kotlin
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.3" }
rootProject.name = "example-paper"
```

The settings plugin configures repositories (JitPack, Maven Central, Paper) and applies the project plugin automatically.

## 2. Configure the build

`build.gradle.kts`

```kotlin
plugins {
    java
}

group = "example"
version = "1.0.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

qavlen {
    platform("paper", "26.3")
    modules { config() }

    paper {
        name.set("ExamplePaper")
        mainClass.set("example.ExamplePlugin")
        generateMetadata.set(true)
    }
}
```

This selects the Paper adapter, adds the Paper API as `compileOnly`, generates `plugin.yml` and packages the plugin with Shadow.

## 3. Write the plugin class

{% tabs %}
{% tab title="Java" %}
`src/main/java/example/ExamplePlugin.java`

```java
package example;

import de.quadrixyt.qavlen.config.YamlConfig;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExamplePlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        var config = YamlConfig.load(getDataFolder().toPath().resolve("config.yml"), ExamplePlugin.class);
        var name = config.getString("server.name", "lobby");
        getLogger().info("Server name: " + name);
    }
}
```
{% endtab %}

{% tab title="Kotlin" %}
Use `kotlin("jvm") version "2.4.21"` instead of `java` in the `plugins` block, then create `src/main/kotlin/example/ExamplePlugin.kt`:

```kotlin
package example

import de.quadrixyt.qavlen.config.YamlConfig
import org.bukkit.plugin.java.JavaPlugin

class ExamplePlugin : JavaPlugin() {
    override fun onEnable() {
        val config = YamlConfig.load(dataFolder.toPath().resolve("config.yml"), ExamplePlugin::class.java)
        val name = config.getString("server.name", "lobby")
        logger.info("Server name: $name")
    }
}
```
{% endtab %}
{% endtabs %}

Add `src/main/resources/config.yml`. On first start Qavlen copies it into the plugin's data folder:

```yaml
server:
  name: lobby
```

## 4. Build and install

```bash
./gradlew qavlenCheck qavlenDependencies assemble qavlenVerifyJar
```

On Windows use `.\gradlew.bat` with the same tasks. Copy `build/libs/example-paper-1.0.0-all.jar` into your server's `plugins/` folder and start the server. The log shows `Server name: lobby`.

To test locally run `./gradlew runServer` (or `runFolia` after selecting `platform("folia")`).

## Add more capabilities

| Goal | Add inside `modules { ... }` |
| --- | --- |
| Inventory GUI | `menu()` |
| Annotated commands | `commands()` |
| Embedded SQLite | `storageSqlite()` |
| MongoDB | `storageMongodb()` |
| Update checks | `updater()` |

See the [module overview](modules.md) for what each one does.

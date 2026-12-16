---
icon: file-lines
---

# Config

`qavlen-config` is your entry point for **configuration files, typed settings, JSON serialization and translations**. There is no separate serialization or language dependency.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules { config() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules { config() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-config</artifactId>
</dependency>
```

Import the BOM first, see [Setting up](../introduction/setting-up.md).
{% endtab %}
{% endtabs %}

## Which API should I use?

| API                                                       | Use it for                                                                             |
| --------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| **Path-based** (`ConfigFile`, `YamlConfig`, `JsonConfig`) | Reading single values with keys like `database.port`                                   |
| **Typed** (`Configs.open<T>`, `bind`)                     | Binding a whole file or section to a Kotlin data class, Java record or bean; also TOML |
| **`JsonCodec`**                                           | Converting objects to and from JSON                                                    |
| **`Translations`**                                        | Language files and messages                                                            |

## Load a file

`ConfigFile.load(path)` picks YAML or JSON from the extension (`.yml`, `.yaml`, `.json`).

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val config = ConfigFile.load(
    Path.of("config.yml"),
    ConfigOptions {
        defaults(mapOf("database" to mapOf("host" to "localhost", "port" to 3306)))
        validator(ConfigValidator.range("database.port", 1, 65535))
    },
)

val port = config.getInt("database.port", 3306)
config.set("database.port", 3307)
config.save()
```
{% endtab %}

{% tab title="Java" %}
```java
ConfigOptions options = ConfigOptions.builder()
    .defaults(Map.of("database", Map.of("host", "localhost", "port", 3306)))
    .validator(ConfigValidator.range("database.port", 1, 65535))
    .build();
ConfigFile config = ConfigFile.load(Path.of("config.yml"), options);
int port = config.getInt("database.port", 3306);
config.set("database.port", 3307);
config.save();
```
{% endtab %}
{% endtabs %}

### Reading values

Paths are separated by dots. Getters such as `getString`, `getInt`, `getLong`, `getDouble`, `getBoolean`, `getList`, `getStringList`, `getIntList` and `getMap` return the **default** (or `null`) when a value is missing. A value of the wrong type throws `ConfigValueException` naming the path, so a typo like `port: 33o6` is reported instead of silently replaced.

## Bundled default files

Put the default file into `src/main/resources` and pass a class loader. Qavlen takes the resource with the same file name as the target.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val messages = YamlConfig.load(dataFolder.toPath().resolve("messages.yml"), javaClass.classLoader)
val config = YamlConfig.load(path = dataFolder.toPath().resolve("config.yml"), resourceOwner = MyPlugin::class.java)
```
{% endtab %}

{% tab title="Java" %}
```java
YamlConfig messages = YamlConfig.load(getDataFolder().toPath().resolve("messages.yml"), getClass().getClassLoader());
YamlConfig config = YamlConfig.load(getDataFolder().toPath().resolve("config.yml"), MyPlugin.class);
```
{% endtab %}
{% endtabs %}

You do **not** need `saveResource()` or `getResourceAsStream()`.

|                  | `load(path)`                    | `load(path, classLoader)`                                   |
| ---------------- | ------------------------------- | ----------------------------------------------------------- |
| File missing     | Created from defaults, or empty | Exact copy of the resource, with comments and formatting    |
| File exists      | Missing defaults are added      | Missing keys of the resource are added, with their comments |
| Resource missing | Not looked up                   | `ConfigException`; no file is created                       |

Updating an existing file is safe:

* Existing values are **never replaced**.
* Keys the resource no longer has stay in the file.
* Missing keys inside sections are added in the right place.
* Comments and quotes in the file are kept.
* If the file and the resource disagree about a value versus a section, loading fails with a `ConfigException` and nothing is written.
* The file is written atomically, and only when keys were added.

## Data classes

Read a section straight into a Kotlin data class, a Java record or a bean.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
data class DatabaseSettings(
    val host: String = "localhost",
    val port: Int = 3306,
    val poolSize: Int = 4,
    val timeout: Duration = Duration.ofSeconds(10),
)

val database = config.bind<DatabaseSettings>("database")
```
{% endtab %}

{% tab title="Java" %}
```java
record Rewards(int dailyCoins, Duration cooldown, List<String> worlds) {}

Rewards rewards = ConfigBinding.bind(config, "rewards", Rewards.class);
```
{% endtab %}
{% endtabs %}

```yaml
database:
  host: db.internal
  pool-size: 8
  timeout: 30s
rewards:
  daily-coins: 50
  cooldown: 20h
  worlds: [world, world_nether]
```

* Property names use **kebab case** in the file: `poolSize` is `pool-size`.
* Durations accept `30s`, `1h30m` or ISO-8601.
* Enum constants ignore case.
* Kotlin default values fill missing keys. A value without a default fails with a message naming the full path, for example `Invalid configuration at 'database.port'`.
* Unknown keys are ignored.

## Safety features

* A file that cannot be parsed is **never overwritten**.
* `load` and `reload()` work on a copy first. If a step fails, the previous values stay in place.
* `save()` validates, writes atomically and skips the write when nothing changed (`isDirty` tells you about unsaved changes).
* `save()` **keeps edits made to the file while the program runs** by merging them with your in-memory changes.
* Duplicate keys are rejected in YAML and JSON.

## Validation and schemas

`ConfigValidator` collects all violations into one `ConfigValidationException`. A `ConfigSchema` declares the expected structure and also reports keys nobody reads, which are usually typos.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val schema = ConfigSchema.builder()
    .required("database.host", ConfigType.STRING)
    .optional("database.port", ConfigType.INTEGER).range("database.port", 1, 65535)
    .optional("mode", ConfigType.STRING).oneOf("mode", "fast", "safe")
    .rejectUnknownKeys()
    .build()

val config = YamlConfig.load(path, ConfigOptions { schema(schema) })
```
{% endtab %}

{% tab title="Java" %}
```java
ConfigSchema schema = ConfigSchema.builder()
    .required("database.host", ConfigType.STRING)
    .optional("database.port", ConfigType.INTEGER)
    .range("database.port", 1, 65535)
    .rejectUnknownKeys()
    .build();
YamlConfig config = YamlConfig.load(path, ConfigOptions.builder().schema(schema).build());
```
{% endtab %}
{% endtabs %}

## Change listeners and hot reload

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val subscription = config.addListener { change ->
    if (change.affects("database")) reconnect()
}
```
{% endtab %}

{% tab title="Java" %}
```java
AutoCloseable subscription = config.addListener(change -> {
    if (change.affects("database")) reconnect();
});
```
{% endtab %}
{% endtabs %}

`reloadIfModified()` only reloads when the file's modification time or size changed, so polling it from a repeating task is cheap. Call `subscription.close()` to remove the listener.

## Migrations

Upgrade old config files version by version. The version is stored under `config-version`; a file without it is version 1.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
ConfigOptions {
    version(3)
    migration(1) { config ->
        config.set("database.host", config.getString("db-host"))
        config.remove("db-host")
    }
    migration(2) { config -> config.set("database.pool-size", 4) }
}
```
{% endtab %}

{% tab title="Java" %}
```java
ConfigOptions options = ConfigOptions.builder()
    .version(3)
    .migration(1, section -> {
        section.set("database.host", section.getString("db-host"));
        section.remove("db-host");
    })
    .migration(2, section -> section.set("database.pool-size", 4))
    .build();
```
{% endtab %}
{% endtabs %}

Before a migrated file is written, the original is copied to `config.yml.v<old>-<timestamp>.bak` (disable with `backups(false)`). Files with a newer version than your code supports are rejected.

## JSON codec

`JsonCodec` converts Kotlin data classes, Java records and beans to JSON and back, including Java time types. Errors name the decoding path.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val codec = JsonCodec.default
val json = codec.encode(profile)
val decoded = codec.decode(json, Profile::class.java)
```
{% endtab %}

{% tab title="Java" %}
```java
JsonCodec codec = JsonCodec.getDefault();
String json = codec.encode(new Profile("Alex", 250));
Profile decoded = codec.decode(json, Profile.class);
```
{% endtab %}
{% endtabs %}

## Translations

The translation builder loads language files (YAML, JSON or `.properties`). Locale fallback tries the exact tag, then the language, then the default locale. Missing keys stay visible as their key.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val translations = Translations.builder()
    .defaultLocale(Locale.ENGLISH)
    .resources(javaClass.classLoader, "lang", listOf(Locale.ENGLISH, Locale.GERMAN))
    .directory(dataFolder.resolve("lang"))
    .build()
val text = translations.format(player.locale(), "shop.bought", placeholder("item", "Diamond"))
```
{% endtab %}

{% tab title="Java" %}
```java
Translations translations = Translations.builder()
    .defaultLocale(Locale.ENGLISH)
    .messages(Locale.ENGLISH, Map.of("shop.title", "Shop"))
    .messages(Locale.GERMAN, Map.of("shop.title", "Laden"))
    .build();
String title = translations.format(Locale.GERMAN, "shop.title", Map.of());
```
{% endtab %}
{% endtabs %}

Use `validate()` to find missing or inconsistent translations and `reload()` to replace all translations atomically.

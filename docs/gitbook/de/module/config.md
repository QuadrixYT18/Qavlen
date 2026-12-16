---
icon: file-lines
---

# Config

`qavlen-config` ist dein Einstieg für **Konfigurationsdateien, typisierte Einstellungen, JSON-Serialisierung und Übersetzungen**. Es gibt keine separate Serialisierungs- oder Sprach-Abhängigkeit.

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

Importiere zuerst die BOM, siehe [Einrichtung](../einfuhrung/setting-up.md).
{% endtab %}
{% endtabs %}

## Welche API nehme ich?

| API                                                        | Dafür                                                                                                      |
| ---------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| **Pfadbasiert** (`ConfigFile`, `YamlConfig`, `JsonConfig`) | Einzelne Werte mit Schlüsseln wie `database.port` lesen                                                    |
| **Typisiert** (`Configs.open<T>`, `bind`)                  | Eine ganze Datei oder Sektion an eine Kotlin-Datenklasse, ein Java-Record oder eine Bean binden; auch TOML |
| **`JsonCodec`**                                            | Objekte in JSON und zurück umwandeln                                                                       |
| **`Translations`**                                         | Sprachdateien und Nachrichten                                                                              |

## Eine Datei laden

`ConfigFile.load(path)` wählt YAML oder JSON anhand der Endung (`.yml`, `.yaml`, `.json`).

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

### Werte lesen

Pfade werden mit Punkten getrennt. Getter wie `getString`, `getInt`, `getLong`, `getDouble`, `getBoolean`, `getList`, `getStringList`, `getIntList` und `getMap` liefern den **Standardwert** (oder `null`), wenn ein Wert fehlt. Ein Wert mit falschem Typ wirft `ConfigValueException` mit dem Pfad. Ein Tippfehler wie `port: 33o6` wird so gemeldet, statt still ersetzt zu werden.

## Mitgelieferte Standarddateien

Lege die Standarddatei in `src/main/resources` und übergib einen Class Loader. Qavlen nimmt die Ressource mit demselben Dateinamen wie das Ziel.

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

Du brauchst **kein** `saveResource()` und kein `getResourceAsStream()`.

|                 | `load(path)`                                   | `load(path, classLoader)`                                        |
| --------------- | ---------------------------------------------- | ---------------------------------------------------------------- |
| Datei fehlt     | Wird aus den Standardwerten erzeugt, oder leer | Exakte Kopie der Ressource, mit Kommentaren und Formatierung     |
| Datei existiert | Fehlende Standardwerte werden ergänzt          | Fehlende Schlüssel der Ressource werden samt Kommentaren ergänzt |
| Ressource fehlt | Wird nicht gesucht                             | `ConfigException`, keine Datei wird angelegt                     |

Das Aktualisieren einer bestehenden Datei ist sicher:

* Vorhandene Werte werden **nie ersetzt**.
* Schlüssel, die die Ressource nicht mehr hat, bleiben in der Datei.
* Fehlende Schlüssel in Sektionen werden an der richtigen Stelle ergänzt.
* Kommentare und Anführungszeichen in der Datei bleiben erhalten.
* Widersprechen sich Datei und Ressource bei Wert gegen Sektion, schlägt das Laden mit `ConfigException` fehl und nichts wird geschrieben.
* Die Datei wird atomar geschrieben, und nur wenn Schlüssel hinzukamen.

## Datenklassen

Lies eine Sektion direkt in eine Kotlin-Datenklasse, ein Java-Record oder eine Bean.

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

* Eigenschaftsnamen nutzen in der Datei **Kebab-Case**: `poolSize` wird zu `pool-size`.
* Zeitspannen akzeptieren `30s`, `1h30m` oder ISO-8601.
* Enum-Konstanten ignorieren Groß-/Kleinschreibung.
* Kotlin-Standardwerte füllen fehlende Schlüssel. Ein Wert ohne Standard schlägt fehl, mit dem vollen Pfad in der Meldung, zum Beispiel `Invalid configuration at 'database.port'`.
* Unbekannte Schlüssel werden ignoriert.

## Sicherheitsfunktionen

* Eine Datei, die sich nicht parsen lässt, wird **nie überschrieben**.
* `load` und `reload()` arbeiten zuerst auf einer Kopie. Schlägt ein Schritt fehl, bleiben die bisherigen Werte.
* `save()` validiert, schreibt atomar und überspringt das Schreiben, wenn sich nichts geändert hat (`isDirty` zeigt ungespeicherte Änderungen).
* `save()` **behält Änderungen, die während der Laufzeit an der Datei gemacht wurden**, indem es sie mit deinen Änderungen im Speicher zusammenführt.
* Doppelte Schlüssel werden in YAML und JSON abgelehnt.

## Validierung und Schemas

`ConfigValidator` sammelt alle Verstöße in einer `ConfigValidationException`. Ein `ConfigSchema` beschreibt die erwartete Struktur und meldet auch Schlüssel, die niemand liest. Das sind meist Tippfehler.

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

## Änderungs-Listener und Hot-Reload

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

`reloadIfModified()` lädt nur neu, wenn sich Änderungszeit oder Größe der Datei geändert haben. Das Abfragen in einer wiederholten Aufgabe ist deshalb günstig. Mit `subscription.close()` entfernst du den Listener.

## Migrationen

Alte Konfigdateien Version für Version aktualisieren. Die Version steht unter `config-version`, eine Datei ohne sie hat Version 1.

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

Vor dem Schreiben einer migrierten Datei wird das Original nach `config.yml.v<alt>-<zeitstempel>.bak` kopiert (abschaltbar mit `backups(false)`). Dateien mit einer neueren Version, als dein Code kennt, werden abgelehnt.

## JSON-Codec

`JsonCodec` wandelt Kotlin-Datenklassen, Java-Records und Beans in JSON und zurück, einschließlich Java-Zeittypen. Fehler nennen den Pfad.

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

## Übersetzungen

Der Translation-Builder lädt Sprachdateien (YAML, JSON oder `.properties`). Die Sprach-Fallback-Reihenfolge ist: genauer Tag, Sprache, Standardsprache. Fehlende Schlüssel bleiben als Schlüssel sichtbar.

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

Mit `validate()` findest du fehlende oder inkonsistente Übersetzungen, mit `reload()` ersetzt du alle Übersetzungen atomar.

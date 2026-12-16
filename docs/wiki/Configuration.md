# Konfiguration

**Deutsch** · [English](Configuration-EN.md)

`qavlen-config` bündelt YAML- und JSON-Dateien, typisierte Einstellungen, JSON-Serialisierung und die sprachunabhängigen Übersetzungsgrundlagen. Plattformen bleiben optional. Wähle `config()` im Gradle-Plugin. Für Minecraft-Komponenten ist die Adventure-Integration verfügbar, wenn Adventure auf dem Klassenpfad liegt.

## JSON-Codec

`JsonCodec` kodiert und dekodiert Kotlin-Data-Classes, Java-Records und Java-Beans einschließlich Java-Zeittypen. Fehler enthalten den betroffenen Datenpfad. Über `toBuilder()` oder `JsonCodec.builder()` kannst du Ausgabeformat, Namensregeln und Jackson-Module anpassen.

```kotlin
val codec = JsonCodec.default
val json = codec.encode(profile)
val decoded = codec.decode(json, Profile::class.java)
```

```java
JsonCodec codec = JsonCodec.getDefault();
String json = codec.encode(new Profile("Alex", 250));
Profile decoded = codec.decode(json, Profile.class);
```

## Die passende API

Für einzelne Schlüssel verwende die pfadbasierte API mit `ConfigFile.load`, `YamlConfig` oder `JsonConfig`. Dateiendungen bestimmen bei `ConfigFile` das Format. Für Data Classes, Records, TOML, externe Werte und Validierung eignet sich die typisierte API mit `Configs`.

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

```java
ConfigOptions options = ConfigOptions.builder()
    .defaults(Map.of("database", Map.of("host", "localhost", "port", 3306)))
    .validator(ConfigValidator.range("database.port", 1, 65535))
    .build();
ConfigFile config = ConfigFile.load(Path.of("config.yml"), options);
config.set("database.port", 3307);
config.save();
```

```java
ConfigFile config = ConfigFile.load(Path.of("config.yml"), ConfigOptions.builder()
    .defaults(Map.of("database", Map.of("host", "localhost", "port", 3306)))
    .build());
int port = config.getInt("database.port", 3306);
```

## Mitgelieferte Standarddateien

Lege beispielsweise `messages.yml` unter `src/main/resources` ab und übergib den Classloader deiner Anwendung an `load`. Fehlt die Zieldatei, übernimmt Qavlen Inhalt und Kommentare. Bei bestehenden Dateien werden nur fehlende Schlüssel ergänzt. Vorhandene Werte, Listen, Kommentare und Anführungszeichen bleiben erhalten. Unbekannte Schlüssel bleiben stehen. Bei Konflikten zwischen Abschnitt und Einzelwert wird nichts geschrieben und eine `ConfigException` ausgelöst. `writeDefaults(false)` hält Ergänzungen nur im Speicher.

```kotlin
val messages = YamlConfig.load(dataFolder.toPath().resolve("messages.yml"), javaClass.classLoader)
val config = YamlConfig.load(path = dataFolder.toPath().resolve("config.yml"), resourceOwner = MyPlugin::class.java)
```

```java
YamlConfig messages = YamlConfig.load(getDataFolder().toPath().resolve("messages.yml"), getClass().getClassLoader());
YamlConfig config = YamlConfig.load(getDataFolder().toPath().resolve("config.yml"), MyPlugin.class);
```

|  | `load(path)` | `load(path, classLoader)` |
| --- | --- | --- |
| Datei fehlt | Wird aus `ConfigOptions` erstellt oder bleibt leer | Wird als genaue Kopie der Ressource mit Kommentaren und Formatierung erstellt |
| Datei existiert | Fehlende Standardwerte aus `ConfigOptions` werden ergänzt | Fehlende Schlüssel werden mit ihren Kommentaren ergänzt |
| Ressource fehlt | Wird nicht gesucht | `ConfigException` mit Ressourcennamen. Es wird keine Datei erstellt |

## Werte lesen

Pfade werden mit Punkten getrennt, etwa `database.port`. Die Getter für String, Int, Long, Double, Boolean und Listen liefern bei fehlenden Werten null oder deinen Standardwert. Ein falscher Typ löst eine `ConfigValueException` mit dem Pfad aus. `getSection` liefert eine mit der Konfiguration verbundene Ansicht.

## Nachrichten und Komponenten

Mit Adventure kannst du Konfigurationswerte als MiniMessage-Komponenten ausgeben. Platzhalterwerte werden als Text eingefügt und können keine MiniMessage-Tags einschleusen. Für die automatische Spielersprache und Plattformintegration siehe die jeweilige Plattformseite.

```kotlin
player.sendMessage(config.getComponent("messages.welcome", "player" to player.name))  // ConfigException when missing
config.getComponentOrNull("messages.motd")                         // null when missing
config.getComponentList("shop.lore", "price" to 250)            // placeholders as {price} or <price>
```

```java
player.sendMessage(config.getComponent("messages.welcome", Map.of("player", player.getName())));
```

## Datenklassen

Binde Abschnitte an Kotlin-Data-Classes, Java-Records oder Beans. Eigenschaften werden in Kebab-Case geschrieben, etwa `poolSize` als `pool-size`. Enum-Werte werden ohne Beachtung der Großschreibung gelesen, Dauern akzeptieren kompakte und ISO-Formate. Kotlin-Standardwerte gelten für fehlende Schlüssel. Fehlende Pflichtwerte und falsche Typen melden den vollständigen Pfad. Unbekannte Schlüssel werden bei der Bindung ignoriert. `ConfigBinding.toMap` erzeugt Standardwerte, `ConfigBinding.write` schreibt eine Instanz zurück.

```kotlin
data class DatabaseSettings(
    val host: String = "localhost",
    val port: Int = 3306,
    val poolSize: Int = 4,
    val timeout: Duration = Duration.ofSeconds(10),
)

val database = config.bind<DatabaseSettings>("database")
```

```java
record Rewards(int dailyCoins, Duration cooldown, List<String> worlds) {}

Rewards rewards = ConfigBinding.bind(config, "rewards", Rewards.class);
```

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

## Standardwerte

Standardwerte ergänzen ausschließlich fehlende Schlüssel. Ein explizites null bleibt erhalten. Bei einem Konflikt zwischen Abschnitt und Einzelwert bricht das Laden mit Pfadangabe ab. Für kommentierte Dateien aus den Ressourcen siehe den vorherigen Abschnitt zu Standarddateien.

## Dateisicherheit

Ungültige Dateien werden nie überschrieben. Laden und Neuladen prüfen und migrieren eine Kopie, bevor sie den aktiven Stand ersetzen. `save()` validiert und schreibt bei Änderungen atomar. `isDirty` zeigt ungespeicherte Änderungen. Zwischenzeitliche Dateibearbeitungen werden mit Änderungen im Speicher zusammengeführt. Bei einem Konflikt am selben Schlüssel gewinnt die Datei, der verworfene Wert wird protokolliert. Eine beschädigte Datei löst `ConfigConflictException` aus. `save(true)` ersetzt die Datei bewusst mit dem Speicherstand. Doppelte Schlüssel werden abgelehnt. YAML-Datumsangaben bleiben Text, große Zahlen bleiben präzise. Kommentare und Schreibweise von Anführungszeichen werden soweit das Format es erlaubt bewahrt.

| Änderung seit dem Laden | Ergebnis von `save()` |
| --- | --- |
| Das Programm ändert `a`, jemand bearbeitet `b` in der Datei | Beide Änderungen bleiben erhalten. |
| Nur die Datei wurde bearbeitet | Die Datei bleibt bestehen, ihre Werte werden übernommen. |
| Beide ändern denselben Schlüssel | Der Dateiwert gewinnt. Der verworfene Speicherwert wird mit seinem Pfad protokolliert. |
| Die Datei enthält nach der Bearbeitung ungültige Daten | Es wird nichts geschrieben. `ConfigConflictException` meldet den Konflikt. |

Neu hinzugefügte Kommentare bleiben beim Zusammenführen erhalten. Mit `ConfigMerge.merge(base, file, memory)` kannst du denselben Abgleich separat verwenden. Ein explizites `null` zählt als vorhandener Wert. `contains` liefert dafür `true`, Standardwerte ersetzen ihn nicht. JSON erlaubt keine Kommentare oder abschließenden Kommata. Die Auflösung von YAML-Aliasen ist begrenzt.

## Validierung

Ein `ConfigValidator` prüft Werte vor dem Übernehmen oder Speichern. Gib im Fehlerfall den Pfad und eine verständliche Meldung zurück. Schlägt die Prüfung beim Neuladen fehl, bleibt die bisherige Konfiguration aktiv.

Ein Validator liefert eine Liste von `ConfigViolation(path, message)`. Qavlen meldet alle gefundenen Verstöße gemeinsam in einer `ConfigValidationException`. Für häufige Regeln stehen `ConfigValidator.required(...)` und `ConfigValidator.range(...)` bereit.

## Schemas

Ein Schema beschreibt erwartete Schlüssel, Typen und Standardwerte. Registriere es in den Optionen, um fehlerhafte Konfigurationen früh zu erkennen. Verwende die typisierte Bindung, wenn deine Einstellungen bereits als Klasse definiert sind.

`ConfigSchema` erkennt auch unbekannte Schlüssel, die kein Getter abfragt. Dadurch fallen Schreibfehler in der Datei auf. Inhalte deklarierter Abschnitte und Listen werden akzeptiert. Der Schlüssel für die Migrationsversion ist ebenfalls zulässig.

```kotlin
val schema = ConfigSchema.builder()
    .required("database.host", ConfigType.STRING)
    .optional("database.port", ConfigType.INTEGER).range("database.port", 1, 65535)
    .optional("mode", ConfigType.STRING).oneOf("mode", "fast", "safe")
    .optional("rewards", ConfigType.SECTION)
    .rejectUnknownKeys()
    .build()

val config = YamlConfig.load(path, ConfigOptions { schema(schema) })
```

```java
ConfigSchema schema = ConfigSchema.builder()
    .required("database.host", ConfigType.STRING)
    .optional("database.port", ConfigType.INTEGER)
    .range("database.port", 1, 65535)
    .optional("mode", ConfigType.STRING)
    .oneOf("mode", "fast", "safe")
    .rejectUnknownKeys()
    .build();
YamlConfig config = YamlConfig.load(path, ConfigOptions.builder().schema(schema).build());
```

```text
Configuration validation failed:
  database.host: is required
  database.port: must be between 1 and 65535
  database.hots: is not a known setting
```

## Änderungen und Neuladen

Listener erhalten Änderungen beim erfolgreichen Neuladen. Lade nach einer externen Änderung erneut und aktualisiere abhängige Dienste erst nach erfolgreicher Validierung. Die bisherige Konfiguration bleibt bei einem Fehler erhalten.

Listener werden auch nach `set` und `remove` für den geänderten Pfad aufgerufen. Nach `reload()` erhalten sie die geänderten Pfade. Sie laufen außerhalb der Konfigurationssperre und dürfen Werte lesen oder ändern. Fehler einzelner Listener werden protokolliert. Mit `subscription.close()` meldest du einen Listener ab. `reloadIfModified()` prüft Änderungszeit und Dateigröße und eignet sich für regelmäßige Prüfungen.

```kotlin
val subscription = config.addListener { change ->
    if (change.affects("database")) reconnect()
}
```

```java
AutoCloseable subscription = config.addListener(change -> {
    if (change.affects("database")) reconnect();
});
```

```kotlin
scheduler.asyncTimer(Duration.ofSeconds(5), Duration.ofSeconds(5)) { config.reloadIfModified() }
```

## Migrationen

Migrationen ändern ältere Rohdaten vor dem Lesen der typisierten Werte. Die Versionsnummer bestimmt, welche Schritte laufen. Vor dem Speichern einer Migration wird die alte Datei als zeitgestempeltes Backup gesichert.

Der Standardname des Versionsschlüssels ist `config-version`. Ohne diesen Schlüssel gilt Version 1. Die Schritte laufen der Reihe nach auf einer Kopie. Sicherungen erhalten einen Namen wie `config.yml.v1-<timestamp>.bak`. Mit `backups(false)` deaktivierst du sie. Bereits vorhandene Sicherungen bleiben erhalten. Dateien mit einer neueren, vom Programm noch nicht unterstützten Version werden abgelehnt.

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

## Streams

YAML und JSON lassen sich auch aus Streams lesen. Verwende diese Variante für bereits geöffnete Ressourcen oder Daten aus deiner Anwendung und beachte die Lebensdauer des Streams beim Aufrufer.

## Übersetzungsgrundlagen

`Translations` lädt Sprachkataloge aus Verzeichnissen, Ressourcen oder Maps. Schlüssel können einen Namensraum haben, etwa `qavlen:command.usage`. Der Suchpfad folgt der Sprache mit Region, der Sprache und der Standardsprache. `reload()` tauscht Kataloge erst nach erfolgreichem Lesen aus. `validate()` meldet fehlende und unbekannte Schlüssel sowie Platzhalterabweichungen. Die Plattformadapter ermitteln die Spielersprache.

```kotlin
val translations = Translations.builder()
    .defaultLocale(Locale.ENGLISH)
    .resources(javaClass.classLoader, "lang", listOf(Locale.ENGLISH, Locale.GERMAN))
    .directory(dataFolder.resolve("lang"))
    .build()
val text = translations.format(player.locale(), "shop.bought", placeholder("item", "Diamond"))
```

```java
Translations translations = Translations.builder()
    .defaultLocale(Locale.ENGLISH)
    .messages(Locale.ENGLISH, Map.of("shop.title", "Shop"))
    .messages(Locale.GERMAN, Map.of("shop.title", "Laden"))
    .build();
String title = translations.format(Locale.GERMAN, "shop.title", Map.of());
```

## Typisierte Konfiguration

Verwende eine Klasse für zusammengehörige Einstellungen und öffne sie mit `Configs`. Das Ergebnis bietet Zugriff auf die aktuellen Werte und kann Änderungen speichern. Kotlin kann reifizierte Helfer nutzen, Java übergibt die Klasse ausdrücklich.

```kotlin
@Configuration("Example plugin configuration")
data class PluginConfig(
    @Comment("Maximum player count")
    @Range(min = 1.0, max = 100.0)
    val maxPlayers: Int = 20,

    @Comment("Database connection")
    val database: DatabaseSettings = DatabaseSettings(database = "example"),

    val messages: MessagesConfig = MessagesConfig(),
)

data class MessagesConfig(val welcome: String = "<green>Welcome, {player}!")

val config = Configs.open<PluginConfig>(dataPath.resolve("config.yml"))
val maxPlayers = config.value.maxPlayers

config.update { copy(maxPlayers = 50) }
config.save()
```

```java
@Configuration(header = "Shop settings")
record ShopConfig(@Comment("Items per page") @Range(min = 1, max = 54) int pageSize, Duration discount) {}

TypedConfig<ShopConfig> config = Configs.open(path, ShopConfig.class);
config.update(current -> new ShopConfig(36, current.discount()));
config.save();
```

```yaml
# Example plugin configuration

# Maximum player count
max-players: 20

# Database connection
database:
  type: MARIADB
  host: localhost
  port: 3306
  ...
```

## Unterstützte Typen

Unterstützt werden einfache Werte, Enums, Dauern, Listen, Maps und verschachtelte Datenklassen beziehungsweise Java-Records und Beans. Achte bei Pflichtfeldern darauf, einen Wert in der Datei oder einen Standard in der Klasse bereitzustellen.

## Laden und speichern

Öffne die Datei und lese die gebundenen Werte. Änderungen werden über die Konfigurationsinstanz vorgenommen und mit `save()` gespeichert. Mit `reload()` liest du externe Änderungen erneut ein.

## Unbekannte und entfernte Schlüssel

Zusätzliche Dateischlüssel werden beim Binden ignoriert. Entfernte Eigenschaften werden nicht automatisch aus der Datei gelöscht. Prüfe bei Umbenennungen eine Migration, damit bestehende Werte erhalten bleiben.

## Typisierte Validierung

Lege Regeln für die gebundenen Werte fest und prüfe sie beim Laden. Fehlermeldungen enthalten den vollständigen Pfad. Ein fehlerhaftes Update lässt den letzten gültigen Stand aktiv.

| Annotation | Bedeutung |
| --- | --- |
| `@Range(min, max)` | Zahl innerhalb der Grenzen |
| `@Length(min, max)` | Textlänge oder Größe einer Liste, Menge oder Map |
| `@Pattern(regex)` | Text entspricht vollständig dem Muster |
| `@NotBlank` | Text enthält mindestens ein Zeichen ohne Leerraum |
| `@Required` | Wert vorhanden und nicht `null` |

```text
Configuration validation failed:
  max-players: expected value between 1 and 100, got 500
  database.port: expected value between 1 and 65535, got 70000
```

## Formate

Die typisierte API unterstützt YAML, JSON und TOML. TOML kennt kein null. Ein null-Wert kann nur dann entfallen, wenn beim erneuten Laden derselbe Standard entsteht. Null in TOML-Listen wird abgelehnt.

## Mitgelieferte typisierte Dateien

Lege die Standarddatei in die Ressourcen. Qavlen kann fehlende Werte aus ihr ergänzen und Kommentare berücksichtigen. Überschreibe vorhandene Werte nur bewusst über die Speicheroptionen.

```kotlin
val config = Configs.open<PluginConfig>(dataFolder.toPath().resolve("config.yml")) { bundled(MyPlugin::class.java) }
```

```java
TypedConfig<PluginConfig> config = Configs.open(path, PluginConfig.class,
    TypedConfigOptions.<PluginConfig>builder().bundled(MyPlugin.class).build());
```

## Formatgrenzen

YAML-Kommentare und Anführungszeichen bleiben beim Umschreiben weitgehend erhalten. Kommentare innerhalb von Flow-Collections wie `[a, b]` lassen sich einzelnen Einträgen nicht zuverlässig zuordnen. Bei TOML gelten zusätzlich die Einschränkungen für null.

|  | YAML | JSON | TOML |
| --- | --- | --- | --- |
| `@Comment` und Kopf für neue Schlüssel | Wird geschrieben | Nicht möglich | Wird nicht geschrieben |
| Manuell geschriebene Kommentare | Bleiben erhalten | Nicht möglich | Gehen beim Umschreiben verloren |
| `null` | Wird gespeichert | Wird gespeichert | Siehe unten |
| Schlüsselreihenfolge | Bleibt erhalten, neue Schlüssel werden angehängt | Bleibt erhalten, neue Schlüssel werden angehängt | Bleibt erhalten, Tabellen folgen gemäß TOML auf einfache Werte |

## Überschreibungen und Quellen

Die Priorität steigt von Klassenvorgaben über Datei und `overrides(map)` bis zu Systemeigenschaften und Umgebungsvariablen. Überschreibungen gelten für einfache Werte und werden nicht in die Datei gespeichert. Ein Update kann einen überschriebenen Wert nicht dauerhaft ändern.

```kotlin
val config = Configs.open<PluginConfig>(path) {
    systemProperties("myplugin")   // -Dmyplugin.database.port=5432
    environment("MYPLUGIN")        // MYPLUGIN_DATABASE_PASSWORD=...
}
```

## Abschnitt an eine Klasse binden

Mit `prefix("database")` bindest du nur diesen Abschnitt. Der Rest der Datei bleibt erhalten und kann beim Speichern normalisiert werden. `@Comment`-Texte werden nur bei Konfigurationen für die gesamte Datei geschrieben.

## Typisierte Migrationen

Konfiguriere Migrationen über den Options-Builder. Sie laufen auf den Rohdaten vor der Dekodierung. Ein Backup mit alter Versionsnummer und Zeitstempel wird vor dem Speichern angelegt. Migrationen werden unabhängig von `writeDefaults` gespeichert.

```kotlin
Configs.open<PluginConfig>(path) {
    version(2)
    migration(1) { section ->
        section.set("database.host", section.get("db-host"))
        section.remove("db-host")
    }
}
```

```java
TypedConfigOptions<PluginConfig> options = TypedConfigOptions.<PluginConfig>builder()
    .version(2)
    .migration(1, section -> {
        section.set("database.host", section.get("db-host"));
        section.remove("db-host");
    })
    .environment("MYPLUGIN")
    .systemProperties("myplugin")
    .build();
TypedConfig<PluginConfig> config = Configs.open(path, PluginConfig.class, options);
```

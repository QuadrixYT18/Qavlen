---
icon: database
---

# Storage

`qavlen-storage` bietet **JDBC-Zugriff mit Connection-Pool** (HikariCP) und Migrationen. Zwei optionale Module ergänzen eingebettetes **SQLite** und **MongoDB**. Es gibt kein ORM: Zeilen mappst du mit einem `RowMapper`.

| Modul | Artefakt | Selektor |
| --- | --- | --- |
| SQL (MariaDB, PostgreSQL, H2, …) | `qavlen-storage` | `storage()` |
| Eingebettetes SQLite | `qavlen-storage-sqlite` | `storageSqlite()` |
| MongoDB | `qavlen-storage-mongodb` | `storageMongodb()` |

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules {
        storage("mariadb") // Standard für storage()
    }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules {
        storage('mariadb')
    }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-storage</artifactId>
</dependency>
<!-- Maven: JDBC-Treiber selbst hinzufügen, zum Beispiel MariaDB -->
```
{% endtab %}
{% endtabs %}

Weitere Werte für `storage(...)`: `postgresql`, `sqlite`, `mongodb`, `h2` oder `none` (SQL ohne verwalteten Treiber). Mit dem Gradle-Plugin wird der JDBC-Treiber automatisch hinzugefügt, bei Maven fügst du ihn selbst hinzu.

## Verbinden und abfragen

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val database = Database.mariadb("localhost", 3306, "game")
    .credentials(user, password)
    .poolSize(8)
    .forbidBlockingWhen(Bukkit::isPrimaryThread)
    .connect()

Migrations(database)
    .add(1, "create players", "CREATE TABLE players (uuid CHAR(36) PRIMARY KEY, coins BIGINT NOT NULL)")
    .migrate()

database.queryFirstAsync("SELECT coins FROM players WHERE uuid = ?", { it.getLong(1) }, player.uniqueId.toString())
    .thenAccept { coins -> logger.info("Player balance: $coins") }
```
{% endtab %}

{% tab title="Java" %}
```java
Database database = Database.postgresql("localhost", 5432, "game").credentials(user, password).connect();
List<String> names = database.query("SELECT name FROM players WHERE coins > ?", row -> row.getString(1), 100);

database.queryFirstAsync(
        "SELECT coins FROM players WHERE uuid = ?",
        row -> row.getLong(1),
        player.getUniqueId().toString())
    .thenAccept(coins -> logger.info("Player balance: " + coins));
```
{% endtab %}
{% endtabs %}

### Gut zu wissen

- Alle Werte werden als **Prepared-Statement-Parameter** gebunden. Nichts wird in SQL zusammengesetzt.
- `query`, `queryFirst`, `update`, `insert` (liefert den erzeugten Schlüssel) und `batch` gibt es synchron und als `...Async`-Varianten mit `CompletableFuture`.
- `transaction { session -> ... }` committet, wenn der Block zurückkehrt, und rollt zurück, wenn er wirft.
- `forbidBlockingWhen` lässt synchrone Aufrufe **werfen**, solange die Prüfung wahr ist. So fängst du versehentliche Abfragen auf dem Game-Thread ab.
- `queryTimeout(Duration)` bricht zu lange laufende Statements ab.
- `close()` wartet auf laufende Abfragen und schließt den Pool.

{% hint style="warning" %}
Führe auf einem Minecraft-Server nie blockierende Abfragen im Main-Thread aus. Nutze die `...Async`-Methoden und `forbidBlockingWhen`.
{% endhint %}

## Migrationen

Migrationen werden mit Prüfsumme in der Tabelle `qavlen_schema_history` gespeichert. Jede Migration läuft in einer eigenen Transaktion, und eine bereits angewendete Migration, die später geändert wurde, wird gemeldet.

## Einstellungen in Konfigurationen

`DatabaseSettings` enthält alles für die Verbindung und kann Teil einer [typisierten Konfiguration](config.md) sein. Halte Geheimnisse in Umgebungsvariablen.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Configuration
data class PluginConfig(val database: DatabaseSettings = DatabaseSettings(database = "coins"))

val config = Configs.open<PluginConfig>(path) { environment("COINS") } // COINS_DATABASE_PASSWORD bleibt aus der Datei
val database = Database.connect(config.value.database)
```
{% endtab %}

{% tab title="Java" %}
```java
var settings = new DatabaseSettings(
    DatabaseType.MARIADB, "localhost", 3306, "coins",
    System.getenv().getOrDefault("DB_USER", "root"),
    System.getenv("DB_PASSWORD"));
try (var database = Database.connect(settings)) {
    // database.query / database.update
}
```
{% endtab %}
{% endtabs %}

`toString()` gibt nie das Passwort aus.

## SQLite

Wähle `storageSqlite()` für eine eingebettete Datenbank in einer einzelnen Datei. Starte mit `SQLiteSettings.builder()` und rufe `file(path)` für dauerhafte Speicherung oder `inMemory` für Tests auf.

- `SQLiteDatabase` serialisiert Operationen auf einer Verbindung und unterstützt Prepared Queries, erzeugte Schlüssel, Batch-Schreibvorgänge, Transaktionen und Savepoints.
- `SQLiteMigrations` verfolgt angewendete Migrationen. WAL-Modus und Snapshots werden unterstützt.
- Mit Shadow musst du das Paket `org.sqlite` und die nativen Ressourcen des SQLite-Treibers intakt lassen. Den Treiber nicht minimieren und seine Service-Metadaten nicht ausschließen.

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen { modules { storageSqlite() } }
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen { modules { storageSqlite() } }
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-storage-sqlite</artifactId>
</dependency>
```
{% endtab %}
{% endtabs %}

## MongoDB

Wähle `storageMongodb()`. Übergib den Connection-String über die Laufzeitkonfiguration, zum Beispiel `MONGODB_URI`. `MongoStorage` mit `MongoSettings` liefert typisierte Collections mit Filtern, CRUD, Upserts, Sortierung, Paging und Async-Helfern. Mit `nativeCollection` oder `nativeDatabase` nutzt du Treiberfunktionen wie TTL-Indizes oder Sessions.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val settings = MongoSettings.builder().uri(System.getenv("MONGODB_URI")).database("qavlen").build()
MongoStorage.connect(settings).use { mongo ->
    val players = mongo.collection("players", BsonDocument::class.java)
    players.findOneAndUpdate(Filters.eq("uuid", playerId), Updates.inc("coins", 10), true)
    val topPlayers = players.page(Filters.gte("coins", 100), Sorts.descending("coins"), 0, 10)
}
```
{% endtab %}

{% tab title="Java" %}
```java
String uri = System.getenv("MONGODB_URI");
var settings = MongoSettings.builder().uri(uri).database("qavlen").build();
try (var mongo = MongoStorage.connect(settings)) {
    var players = mongo.collection("players", BsonDocument.class);
    players.findOneAndUpdate(Filters.eq("uuid", playerId), Updates.inc("coins", 10), true);
    var topPlayers = players.page(Filters.gte("coins", 100), Sorts.descending("coins"), 0, 10);
}
```
{% endtab %}
{% endtabs %}

{% hint style="info" %}
MongoDB-Transaktionen und Change Streams benötigen ein Replica Set oder einen Sharded-Cluster.
{% endhint %}

## Datenbank wechseln

`DatabaseMigrationManager` kopiert alle Daten, wenn sich die konfigurierte Datenbank ändert, zum Beispiel von SQLite zu MariaDB. Eine Statusdatei merkt sich, welche Datenbank aktiv ist.

- Die Zieldatenbank muss **leer** sein.
- Das Kopieren läuft in einer Transaktion und wird nur committet, wenn die Zeilenzahlen aller Tabellen übereinstimmen.
- Schlägt etwas fehl, bleibt die alte Datenbank aktiv.
- Tabellen mit Auto-Increment-Spalten, Fremdschlüsseln oder sekundären und eindeutigen Indizes werden abgelehnt, bevor etwas geschrieben wird.
